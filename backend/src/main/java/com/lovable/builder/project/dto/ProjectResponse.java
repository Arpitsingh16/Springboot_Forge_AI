package com.lovable.builder.project.dto;

import com.lovable.builder.user.dto.UserProfileResponse;

import java.time.Instant;

public record ProjectResponse(
        Long id,
        String name,
        Boolean isPublic,
        Instant createdAt,
        Instant updatedAt,
        UserProfileResponse owner
) {
}
