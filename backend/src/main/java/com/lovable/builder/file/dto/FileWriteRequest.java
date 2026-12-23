package com.lovable.builder.file.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FileWriteRequest(
        @NotNull @Size(max = 2_097_152) String content,
        @Size(max = 128) String contentType
) {
}
