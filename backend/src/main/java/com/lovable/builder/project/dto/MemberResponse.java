package com.lovable.builder.project.dto;

import com.lovable.builder.project.entity.ProjectRole;

import java.time.Instant;

public record MemberResponse(
        Long userId,
        String username,
        String name,
        ProjectRole projectRole,
        Instant invitedAt,
        Instant acceptedAt
) {
}
