package com.lovable.builder.common.util;

import com.lovable.builder.common.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PathValidatorTest {

    @Test
    void normalizesLeadingSlashAndValidNestedPaths() {
        assertThat(PathValidator.normalizeRelativePath("/src/App.tsx")).isEqualTo("src/App.tsx");
        assertThat(PathValidator.normalizeRelativePath("index.html")).isEqualTo("index.html");
        assertThat(PathValidator.normalizeRelativePath("assets/logo-1.svg")).isEqualTo("assets/logo-1.svg");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "../secret.txt",
            "src/../../etc/passwd",
            "src//app.js",
            "folder/",
            "bad\0name.txt",
            "has space.txt"
    })
    void rejectsUnsafePaths(String invalidPath) {
        assertThatThrownBy(() -> PathValidator.normalizeRelativePath(invalidPath))
                .isInstanceOf(BadRequestException.class);
    }
}
