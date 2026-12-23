package com.lovable.builder.user.dto;

public record UserProfileResponse(
        Long id,
        String username,
        String name,
        String systemRole
) {
}
