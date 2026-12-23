package com.lovable.builder.project.dto;

import java.time.Instant;

public record ProjectSummaryResponse(
        Long id,
        String name,
        String projectName,
        Boolean isPublic,
        Instant createdAt,
        Instant updatedAt
) {
}
