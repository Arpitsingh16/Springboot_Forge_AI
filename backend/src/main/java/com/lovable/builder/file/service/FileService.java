package com.lovable.builder.file.service;

import com.lovable.builder.file.dto.FileContentResponse;
import com.lovable.builder.file.dto.FileNode;
import com.lovable.builder.file.dto.FileWriteRequest;

import java.util.List;

public interface FileService {
    List<FileNode> getFileTree(Long projectId);

    FileContentResponse getFileContent(Long projectId, String path);

    FileContentResponse writeFile(Long projectId, String path, FileWriteRequest request);

    void deleteFile(Long projectId, String path);
}
