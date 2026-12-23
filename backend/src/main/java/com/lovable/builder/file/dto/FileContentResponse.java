package com.lovable.builder.file.dto;

public record FileContentResponse(
        String path,
        String content,
        String contentType,
        Long size
) {
}
