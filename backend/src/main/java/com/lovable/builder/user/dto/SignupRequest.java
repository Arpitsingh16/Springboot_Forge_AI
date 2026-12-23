package com.lovable.builder.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank @Email @Size(max = 255) String username,
        @NotBlank @Size(min = 1, max = 100) String name,
        @NotBlank @Size(min = 8, max = 72) String password
) {
}
