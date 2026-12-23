package com.lovable.builder.file.controller;

import com.lovable.builder.file.dto.FileContentResponse;
import com.lovable.builder.file.dto.FileNode;
import com.lovable.builder.file.dto.FileWriteRequest;
import com.lovable.builder.file.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/files")
@RequiredArgsConstructor
@Tag(name = "Project Files", description = "Browse, read, create/update, and delete project files safely")
public class FileController {

    private final FileService fileService;

    @GetMapping
    @Operation(summary = "List file tree for a project (member or public project)")
    public ResponseEntity<List<FileNode>> getFileTree(@PathVariable Long projectId) {
        return ResponseEntity.ok(fileService.getFileTree(projectId));
    }

    @GetMapping("/{*path}")
    @Operation(summary = "Read file content by project-relative path")
    public ResponseEntity<FileContentResponse> getFile(@PathVariable Long projectId,
                                                       @PathVariable String path) {
        return ResponseEntity.ok(fileService.getFileContent(projectId, path));
    }

    @PutMapping("/{*path}")
    @Operation(summary = "Create or update a file (OWNER or EDITOR only)")
    public ResponseEntity<FileContentResponse> writeFile(@PathVariable Long projectId,
                                                         @PathVariable String path,
                                                         @RequestBody @Valid FileWriteRequest request) {
        return ResponseEntity.ok(fileService.writeFile(projectId, path, request));
    }

    @DeleteMapping("/{*path}")
    @Operation(summary = "Delete a file (OWNER or EDITOR only)")
    public ResponseEntity<Void> deleteFile(@PathVariable Long projectId,
                                           @PathVariable String path) {
        fileService.deleteFile(projectId, path);
        return ResponseEntity.noContent().build();
    }
}
