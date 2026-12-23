package com.lovable.builder.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateChatSessionRequest(
        @NotBlank @Size(max = 200) String title
) {
}
