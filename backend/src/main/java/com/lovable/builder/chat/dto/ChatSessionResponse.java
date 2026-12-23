package com.lovable.builder.chat.dto;

import java.time.Instant;

public record ChatSessionResponse(
        Long id,
        Long projectId,
        String title,
        Instant createdAt,
        Instant updatedAt
) {
}
