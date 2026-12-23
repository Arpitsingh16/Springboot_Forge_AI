package com.lovable.builder.user.dto;

public record AuthResponse(
        String token,
        String refreshToken,
        long expiresInSeconds,
        UserProfileResponse user
) {
}
