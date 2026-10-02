package com.inditex.sos.cuadretec.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecRepository;
import com.inditex.sos.cuadretec.infrastructure.CuadreTecWorkbook;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

class CuadreTecWorkspaceServiceTest {
    @TempDir java.nio.file.Path temp;
    private CuadreTecRepository repository;private CuadreTecWorkspaceService service;
    @BeforeEach void setUp(){JdbcDataSource ds=new JdbcDataSource();ds.setURL("jdbc:h2:file:"+temp.resolve("db"));ds.setUser("sa");CuadreTecProperties p=new CuadreTecProperties();p.setOutputDir(temp.resolve("none").toString());p.setExportsDir(temp.resolve("exports").toString());p.setBackupsDir(temp.resolve("backups").toString());repository=new CuadreTecRepository(new JdbcTemplate(ds),new TransactionTemplate(new DataSourceTransactionManager(ds)),new CuadreTecWorkbook(),p);repository.initialize();ObjectMapper mapper=new ObjectMapper().registerModule(new JavaTimeModule());service=new CuadreTecWorkspaceService(repository,mapper,p);}
    @Test void roundTripRestoresLogicalWorkspaceAndCreatesPreImportBackup()throws Exception{repository.reconcile(List.of(row("1")),true);long id=repository.all(CuadreTecRepository.State.ACTIVE).getFirst().recordId();repository.updateComment(id,"nota",0,"test");var exported=service.exportWorkspace();byte[] zip=Files.readAllBytes(service.download(exported.id()));repository.reconcile(List.of(row("2")),true);var result=service.importWorkspace(new MockMultipartFile("file","workspace.zip","application/zip",zip));assertThat(repository.countAll()).isEqualTo(1);assertThat(repository.find(id).row().comentario()).isEqualTo("nota");assertThat(temp.resolve("backups").resolve(result.backup())).exists();}
    @Test void rejectsTraversalAndUnexpectedEntries()throws Exception{byte[] zip=zip("../data.json","{}");assertThatThrownBy(()->service.importWorkspace(new MockMultipartFile("file","bad.zip","application/zip",zip))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no permitida");}
    @Test void rejectsInvalidMetadataChecksum()throws Exception{byte[] zip=zipPair("{\"format\":\"cuadre-tec-workspace\",\"schemaVersion\":1,\"exportedAt\":\"2026-01-01T00:00:00Z\",\"checksum\":\"bad\",\"records\":0}","{\"active\":[],\"disappeared\":[],\"events\":[],\"metadata\":{}}");assertThatThrownBy(()->service.importWorkspace(new MockMultipartFile("file","bad.zip","application/zip",zip))).hasMessageContaining("Checksum");}
    private static CuadreTecRow row(String id){return new CuadreTecRow(id,"","OK","OK",99,false,"","STORE","2026","","G"+id,"TN"+id,"","","","","","https://example.test/"+id,"",0,0,0,0,0,0,0,0,0,0,Map.of());}
    private static byte[] zip(String name,String value)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(out)){zip.putNextEntry(new ZipEntry(name));zip.write(value.getBytes());}return out.toByteArray();}
    private static byte[] zipPair(String metadata,String data)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(out)){for(String[] entry:new String[][]{{"metadata.json",metadata},{"data.json",data}}){zip.putNextEntry(new ZipEntry(entry[0]));zip.write(entry[1].getBytes());zip.closeEntry();}}return out.toByteArray();}
}
