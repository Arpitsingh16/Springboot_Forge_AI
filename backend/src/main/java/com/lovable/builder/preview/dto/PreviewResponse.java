package com.lovable.builder.preview.dto;

import com.lovable.builder.preview.entity.PreviewStatus;

import java.time.Instant;

public record PreviewResponse(
        Long id,
        Long projectId,
        String previewUrl,
        PreviewStatus status,
        Instant startedAt,
        Instant terminatedAt,
        Instant createdAt
) {
}
