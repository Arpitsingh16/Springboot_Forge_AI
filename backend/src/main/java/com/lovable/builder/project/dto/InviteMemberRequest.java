package com.lovable.builder.project.dto;

import com.lovable.builder.project.entity.ProjectRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InviteMemberRequest(
        @NotBlank @Email @Size(max = 255) String username,
        @NotNull ProjectRole role
) {
}
