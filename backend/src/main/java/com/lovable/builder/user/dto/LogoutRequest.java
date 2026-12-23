package com.lovable.builder.user.dto;

import jakarta.validation.constraints.Size;

public record LogoutRequest(
        @Size(max = 256) String refreshToken
) {
}
