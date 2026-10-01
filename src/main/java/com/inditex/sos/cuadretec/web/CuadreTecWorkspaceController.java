package com.inditex.sos.cuadretec.web;

import com.inditex.sos.cuadretec.application.CuadreTecWorkspaceService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/cuadre-tec/workspace")
public class CuadreTecWorkspaceController {
    private final CuadreTecWorkspaceService service;
    public CuadreTecWorkspaceController(CuadreTecWorkspaceService service){this.service=service;}
    @PostMapping("/export") public CuadreTecWorkspaceService.ExportResult export(){return service.exportWorkspace();}
    @GetMapping("/exports/{id}/download") public ResponseEntity<InputStreamResource> download(@PathVariable String id)throws IOException{Path file=service.download(id);return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/zip")).contentLength(Files.size(file)).header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.getFileName().toString()).build().toString()).body(new InputStreamResource(Files.newInputStream(file)));}
    @PostMapping(path="/import",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) public CuadreTecWorkspaceService.ImportResult importWorkspace(@RequestParam("file") MultipartFile file){return service.importWorkspace(file);}
    @PostMapping("/open-folder") public Map<String,String> openFolder(){service.openFolder();return Map.of("status","opened");}
}
