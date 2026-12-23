package com.lovable.builder.file.storage;

import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.config.AppProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class LocalFileStorageAdapter implements FileStoragePort {

    private final Path rootDirectory;

    public LocalFileStorageAdapter(AppProperties appProperties) {
        this.rootDirectory = Path.of(appProperties.getStorage().getLocalRoot()).toAbsolutePath().normalize();
    }

    @Override
    public void putTextFile(String storageKey, String content) {
        Path target = resolveSafe(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, content, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to write file to storage", ex);
        }
    }

    @Override
    public String readTextFile(String storageKey) {
        Path target = resolveSafe(storageKey);
        if (!Files.exists(target)) {
            throw new ResourceNotFoundException("ProjectFile", storageKey);
        }
        try {
            return Files.readString(target, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read file from storage", ex);
        }
    }

    @Override
    public void deleteFile(String storageKey) {
        Path target = resolveSafe(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to delete file from storage", ex);
        }
    }

    private Path resolveSafe(String storageKey) {
        Path resolved = rootDirectory.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootDirectory)) {
            throw new BadRequestException("Unsafe storage key rejected");
        }
        return resolved;
    }
}
