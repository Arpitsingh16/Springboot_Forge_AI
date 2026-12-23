package com.lovable.builder.file.service.impl;

import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.common.util.PathValidator;
import com.lovable.builder.config.AppProperties;
import com.lovable.builder.file.dto.FileContentResponse;
import com.lovable.builder.file.dto.FileNode;
import com.lovable.builder.file.dto.FileWriteRequest;
import com.lovable.builder.file.entity.ProjectFile;
import com.lovable.builder.file.repository.ProjectFileRepository;
import com.lovable.builder.file.service.FileService;
import com.lovable.builder.file.storage.FileStoragePort;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.service.ProjectAccessService;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private final ProjectFileRepository projectFileRepository;
    private final ProjectAccessService projectAccessService;
    private final FileStoragePort fileStoragePort;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final AppProperties appProperties;

    @Override
    @Transactional(readOnly = true)
    public List<FileNode> getFileTree(Long projectId) {
        projectAccessService.requireReadableProject(projectId);
        return projectFileRepository.findAllByProjectIdOrderByPathAsc(projectId).stream()
                .map(file -> new FileNode(
                        file.getPath(),
                        file.getUpdatedAt(),
                        file.getSizeBytes(),
                        "file"
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FileContentResponse getFileContent(Long projectId, String rawPath) {
        projectAccessService.requireReadableProject(projectId);
        String path = PathValidator.normalizeRelativePath(rawPath);

        ProjectFile file = projectFileRepository.findByProjectIdAndPath(projectId, path)
                .orElseThrow(() -> new ResourceNotFoundException("ProjectFile", path));
        String content = fileStoragePort.readTextFile(file.getStorageKey());
        return new FileContentResponse(file.getPath(), content, file.getContentType(), file.getSizeBytes());
    }

    @Override
    @Transactional
    public FileContentResponse writeFile(Long projectId, String rawPath, FileWriteRequest request) {
        Project project = projectAccessService.requireEditableProject(projectId);
        Long userId = currentUserService.getCurrentUserId();
        User actor = userRepository.getReferenceById(userId);

        String path = PathValidator.normalizeRelativePath(rawPath);
        long byteSize = request.content().getBytes(StandardCharsets.UTF_8).length;
        if (byteSize > appProperties.getStorage().getMaxFileSizeBytes()) {
            throw new BadRequestException("File size exceeds maximum allowed limit");
        }

        String storageKey = "projects/" + projectId + "/" + path;
        String contentType = (request.contentType() != null && !request.contentType().isBlank())
                ? request.contentType().trim()
                : inferContentType(path);

        fileStoragePort.putTextFile(storageKey, request.content());

        ProjectFile entity = projectFileRepository.findByProjectIdAndPath(projectId, path)
                .orElseGet(() -> ProjectFile.builder()
                        .project(project)
                        .path(path)
                        .createdBy(actor)
                        .build());
        entity.setStorageKey(storageKey);
        entity.setSizeBytes(byteSize);
        entity.setContentType(contentType);
        entity.setUpdatedBy(actor);
        entity = projectFileRepository.save(entity);

        return new FileContentResponse(entity.getPath(), request.content(), entity.getContentType(), entity.getSizeBytes());
    }

    @Override
    @Transactional
    public void deleteFile(Long projectId, String rawPath) {
        projectAccessService.requireEditableProject(projectId);
        String path = PathValidator.normalizeRelativePath(rawPath);

        ProjectFile file = projectFileRepository.findByProjectIdAndPath(projectId, path)
                .orElseThrow(() -> new ResourceNotFoundException("ProjectFile", path));
        fileStoragePort.deleteFile(file.getStorageKey());
        projectFileRepository.delete(file);
    }

    private String inferContentType(String path) {
        String lower = path.toLowerCase();
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".js") || lower.endsWith(".jsx")) return "application/javascript";
        if (lower.endsWith(".ts") || lower.endsWith(".tsx")) return "application/typescript";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".md")) return "text/markdown";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        return "text/plain";
    }
}
