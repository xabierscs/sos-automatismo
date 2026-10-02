package com.inditex.sos.cuadretec.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecRepository;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CuadreTecWorkspaceService {
    private static final Set<String> ENTRIES = Set.of("metadata.json", "data.json");
    private final CuadreTecRepository repository;
    private final ObjectMapper mapper;
    private final Path exports;
    private final Path backups;
    private final long maxImportSize;
    private final int schemaVersion;
    private final ReentrantLock lock = new ReentrantLock();

    public CuadreTecWorkspaceService(CuadreTecRepository repository, ObjectMapper mapper, CuadreTecProperties properties) {
        this.repository=repository;this.mapper=mapper;exports=Path.of(properties.getExportsDir()).toAbsolutePath().normalize();
        backups=Path.of(properties.getBackupsDir()).toAbsolutePath().normalize();maxImportSize=properties.getMaxImportSize();schemaVersion=properties.getSchemaVersion();
    }

    public ExportResult exportWorkspace() {
        if(!lock.tryLock())throw new IllegalStateException("Ya hay una operación de workspace en curso");
        try{return createPackage(exports,"workspace");}finally{lock.unlock();}
    }
    public Path download(String id) {
        if(id==null||!id.matches("[a-zA-Z0-9-]+"))throw new IllegalArgumentException("Identificador de workspace no válido");
        Path file=exports.resolve("cuadre-tec-workspace-"+id+".zip").normalize();
        if(!file.getParent().equals(exports)||!Files.isRegularFile(file))throw new IllegalArgumentException("Workspace no encontrado");return file;
    }
    public ImportResult importWorkspace(MultipartFile file) {
        if(!lock.tryLock())throw new IllegalStateException("Ya hay una operación de workspace en curso");
        try {
            if(file==null||file.isEmpty()||file.getOriginalFilename()==null||!file.getOriginalFilename().toLowerCase(java.util.Locale.ROOT).endsWith(".zip"))throw new IllegalArgumentException("Seleccione un ZIP de workspace");
            if(file.getSize()>maxImportSize)throw new IllegalArgumentException("El workspace supera el tamaño máximo");
            byte[] bytes=file.getBytes(); PackageContents contents=read(bytes);
            Metadata metadata=mapper.readValue(contents.metadata(),Metadata.class);
            if(!"cuadre-tec-workspace".equals(metadata.format()))throw new IllegalArgumentException("Formato de workspace no compatible");
            if(metadata.schemaVersion()!=schemaVersion)throw new IllegalArgumentException("schemaVersion no compatible: "+metadata.schemaVersion());
            if(!sha256(contents.data()).equalsIgnoreCase(metadata.checksum()))throw new IllegalArgumentException("Checksum del workspace no válido");
            CuadreTecRepository.Snapshot snapshot=mapper.readValue(contents.data(),CuadreTecRepository.Snapshot.class);
            validateSnapshot(snapshot,metadata);
            ExportResult backup=createPackage(backups,"pre-import");
            repository.restore(snapshot);
            return new ImportResult(snapshot.active().size(),backup.basename(),"Workspace importado correctamente");
        } catch(IOException exception){throw new IllegalStateException("No se pudo importar el workspace",exception);} finally{lock.unlock();}
    }
    public void openFolder(){try{Files.createDirectories(exports);new ProcessBuilder("explorer.exe",exports.toString()).start();}catch(IOException e){throw new IllegalStateException("No se pudo abrir la carpeta de workspaces",e);}}

    private ExportResult createPackage(Path folder,String prefix) {
        try {
            Files.createDirectories(folder);CuadreTecRepository.Snapshot snapshot=repository.snapshot();byte[] data=mapper.writeValueAsBytes(snapshot);String checksum=sha256(data);
            String id=DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(java.time.ZoneId.systemDefault()).format(Instant.now())+"-"+UUID.randomUUID().toString().substring(0,8);
            Metadata metadata=new Metadata("cuadre-tec-workspace",schemaVersion,Instant.now(),checksum,snapshot.active().size());
            String basename="cuadre-tec-"+prefix+"-"+id+".zip";if(prefix.equals("workspace"))basename="cuadre-tec-workspace-"+id+".zip";
            Path target=folder.resolve(basename);try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(target))){entry(zip,"metadata.json",mapper.writeValueAsBytes(metadata));entry(zip,"data.json",data);}
            return new ExportResult(id,basename,"/api/cuadre-tec/workspace/exports/"+id+"/download",metadata);
        }catch(IOException e){throw new IllegalStateException("No se pudo exportar el workspace",e);}
    }
    private PackageContents read(byte[] archive)throws IOException {
        byte[] metadata=null,data=null;java.util.Set<String> seen=new java.util.HashSet<>();long expanded=0;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(archive))){ZipEntry entry;while((entry=zip.getNextEntry())!=null){String name=entry.getName();if(entry.isDirectory()||name.contains("..")||name.startsWith("/")||name.contains("\\")||!ENTRIES.contains(name)||!seen.add(name))throw new IllegalArgumentException("Entrada ZIP no permitida: "+name);byte[] value=readLimited(zip,maxImportSize-expanded);expanded+=value.length;if(expanded>maxImportSize)throw new IllegalArgumentException("Contenido ZIP demasiado grande");if(name.equals("metadata.json"))metadata=value;else data=value;}}
        if(!seen.equals(ENTRIES)||metadata==null||data==null)throw new IllegalArgumentException("El ZIP debe contener exactamente metadata.json y data.json");return new PackageContents(metadata,data);
    }
    private static byte[] readLimited(InputStream input,long limit)throws IOException {ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int read;long total=0;while((read=input.read(buffer))>=0){total+=read;if(total>limit)throw new IllegalArgumentException("Contenido ZIP demasiado grande");out.write(buffer,0,read);}return out.toByteArray();}
    private static void validateSnapshot(CuadreTecRepository.Snapshot snapshot,Metadata metadata){long count=(long)snapshot.active().size()+snapshot.disappeared().size();if(count!=metadata.records())throw new IllegalArgumentException("Número de registros incoherente");java.util.Set<Long> ids=new java.util.HashSet<>();for(var row:concat(snapshot.active(),snapshot.disappeared()))if(!ids.add(row.recordId()))throw new IllegalArgumentException("RECORD_ID duplicado en workspace");for(var event:snapshot.events())if(!ids.contains(event.recordId()))throw new IllegalArgumentException("Evento huérfano en workspace");}
    private static <T> List<T> concat(List<T>a,List<T>b){java.util.ArrayList<T> result=new java.util.ArrayList<>(a);result.addAll(b);return result;}
    private static void entry(ZipOutputStream zip,String name,byte[] value)throws IOException{zip.putNextEntry(new ZipEntry(name));zip.write(value);zip.closeEntry();}
    private static String sha256(byte[] value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));}catch(NoSuchAlgorithmException impossible){throw new IllegalStateException("SHA-256 no disponible",impossible);}}
    public record Metadata(String format,int schemaVersion,Instant exportedAt,String checksum,long records){}
    public record ExportResult(String id,String basename,String downloadUrl,Metadata metadata){}
    public record ImportResult(long records,String backup,String message){}
    private record PackageContents(byte[] metadata,byte[] data){}
}
