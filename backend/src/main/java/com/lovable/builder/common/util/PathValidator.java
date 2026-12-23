package com.lovable.builder.common.util;

import com.lovable.builder.common.error.BadRequestException;

import java.nio.file.Path;
import java.util.regex.Pattern;

public final class PathValidator {

    private static final Pattern SAFE_SEGMENT = Pattern.compile("^[a-zA-Z0-9._\\-/]+$");

    private PathValidator() {
    }

    /**
     * Normalizes a project-relative file path and strictly rejects traversal, null bytes,
     * backslashes, leading/trailing unsafe segments, and absolute paths.
     */
    public static String normalizeRelativePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            throw new BadRequestException("File path must not be blank");
        }
        if (rawPath.indexOf('\0') >= 0) {
            throw new BadRequestException("File path contains invalid characters");
        }

        String candidate = rawPath.replace('\\', '/').trim();
        while (candidate.startsWith("/")) {
            candidate = candidate.substring(1);
        }
        if (candidate.isEmpty() || candidate.endsWith("/")) {
            throw new BadRequestException("File path must point to a file");
        }
        if (candidate.contains("..") || candidate.contains("//") || !SAFE_SEGMENT.matcher(candidate).matches()) {
            throw new BadRequestException("Invalid or unsafe file path: " + rawPath);
        }

        Path normalized = Path.of(candidate).normalize();
        String result = normalized.toString().replace('\\', '/');
        if (result.isEmpty() || result.startsWith("/") || result.startsWith("..") || normalized.isAbsolute()) {
            throw new BadRequestException("Invalid or unsafe file path: " + rawPath);
        }
        if (result.length() > 512) {
            throw new BadRequestException("File path exceeds maximum length of 512 characters");
        }
        return result;
    }
}
