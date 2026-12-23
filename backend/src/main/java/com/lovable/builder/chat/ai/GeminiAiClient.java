package com.lovable.builder.chat.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.common.error.QuotaExceededException;
import com.lovable.builder.common.util.PathValidator;
import com.lovable.builder.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GeminiAiClient {

    private static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com";
    private static final String DEFAULT_MODEL = "gemini-2.5-flash";
    private static final int MAX_CONTEXT_CHARS = 60_000;

    private static final String SYSTEM_INSTRUCTION = """
            You are an expert senior frontend designer and engineer inside an AI Website Builder.
            Generate complete, modern, visually polished, responsive websites using HTML5, CSS3, and vanilla JavaScript.

            Rules:
            - Always output valid JSON matching the required schema with fields: assistantReply and files.
            - Use clean relative file paths such as "index.html", "styles.css", and "app.js".
            - In index.html, link CSS with <link rel="stylesheet" href="styles.css"> and JS with <script src="app.js"></script>.
            - Make the site look production-ready: strong typography, balanced spacing, responsive layout, cohesive color palette, hover transitions, accessible markup, and working interactive JavaScript (e.g., mobile nav toggle, smooth scroll, filters, or contact form validation/feedback).
            - Never reference broken local image files; use clean CSS gradients, inline SVGs, or typography/icon cards instead.
            - When existing files are provided, update them thoughtfully to satisfy the user's request while keeping working sections intact.
            - Keep assistantReply concise (1-3 sentences) summarizing what you built or updated.
            """;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public GeminiAiClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public AiGenerationResult generate(AppProperties.Ai aiConfig,
                                       String projectName,
                                       String prompt,
                                       Map<String, String> existingFiles) {
        String apiKey = aiConfig.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new BadRequestException(
                    "Gemini API key is not configured. Set GEMINI_API_KEY (or LLM_API_KEY) environment variable.");
        }

        String baseUrl = normalizeBaseUrl(aiConfig.getBaseUrl());
        String model = resolveModel(aiConfig.getModel());
        String endpoint = baseUrl + "/v1beta/models/" + model + ":generateContent";

        try {
            String requestBody = objectMapper.writeValueAsString(buildRequestPayload(projectName, prompt, existingFiles));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey.trim())
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            handleHttpError(response.statusCode(), model);
            return parseGeminiResponse(response.body(), model);
        } catch (BadRequestException | QuotaExceededException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Gemini generation request was interrupted", ex);
        } catch (IOException ex) {
            log.warn("Gemini API I/O failure for model={}: {}", model, ex.getMessage());
            throw new BadRequestException("Unable to reach Gemini API right now. Please try again.");
        }
    }

    Map<String, Object> buildRequestPayload(String projectName, String prompt, Map<String, String> existingFiles) {
        StringBuilder userContent = new StringBuilder();
        userContent.append("Project name: ").append(projectName).append("\n\n");
        userContent.append("User request:\n").append(prompt).append("\n");

        if (existingFiles != null && !existingFiles.isEmpty()) {
            userContent.append("\nExisting project files:\n");
            int usedChars = 0;
            for (Map.Entry<String, String> entry : existingFiles.entrySet()) {
                String content = entry.getValue() == null ? "" : entry.getValue();
                if (usedChars + content.length() > MAX_CONTEXT_CHARS) {
                    userContent.append("- ").append(entry.getKey()).append(" (omitted due to size)\n");
                    continue;
                }
                userContent.append("\n--- FILE: ").append(entry.getKey()).append(" ---\n")
                        .append(content)
                        .append("\n--- END FILE ---\n");
                usedChars += content.length();
            }
        }

        Map<String, Object> fileItemProperties = new LinkedHashMap<>();
        fileItemProperties.put("path", Map.of("type", "STRING", "description", "Relative path like index.html, styles.css, or app.js"));
        fileItemProperties.put("content", Map.of("type", "STRING", "description", "Complete file source code"));
        fileItemProperties.put("contentType", Map.of("type", "STRING", "description", "MIME type such as text/html, text/css, or application/javascript"));

        Map<String, Object> fileSchema = Map.of(
                "type", "OBJECT",
                "properties", fileItemProperties,
                "required", List.of("path", "content", "contentType")
        );

        Map<String, Object> responseSchema = Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "assistantReply", Map.of("type", "STRING", "description", "Short summary of what was generated or updated"),
                        "files", Map.of("type", "ARRAY", "items", fileSchema)
                ),
                "required", List.of("assistantReply", "files")
        );

        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", 0.7);
        generationConfig.put("responseMimeType", "application/json");
        generationConfig.put("responseSchema", responseSchema);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", SYSTEM_INSTRUCTION))
        ));
        payload.put("contents", List.of(
                Map.of("role", "user", "parts", List.of(Map.of("text", userContent.toString())))
        ));
        payload.put("generationConfig", generationConfig);
        return payload;
    }

    AiGenerationResult parseGeminiResponse(String responseBody, String model) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new BadRequestException("Gemini returned no generation candidates. Try rephrasing your prompt.");
            }

            JsonNode textNode = candidates.get(0).path("content").path("parts").path(0).path("text");
            if (textNode.isMissingNode() || textNode.asText().isBlank()) {
                throw new BadRequestException("Gemini returned an empty response.");
            }

            String rawJson = stripCodeFence(textNode.asText().trim());
            JsonNode parsed = objectMapper.readTree(rawJson);

            String assistantReply = parsed.path("assistantReply").asText("Generated website files.");
            JsonNode filesNode = parsed.path("files");
            if (!filesNode.isArray() || filesNode.isEmpty()) {
                throw new BadRequestException("Gemini response did not include any generated files.");
            }

            List<GeneratedFileChange> changes = new ArrayList<>();
            List<Map<String, Object>> toolCalls = new ArrayList<>();
            for (JsonNode fileNode : filesNode) {
                String rawPath = fileNode.path("path").asText("");
                String content = fileNode.path("content").asText("");
                String contentType = fileNode.path("contentType").asText("text/plain");
                String safePath = PathValidator.normalizeRelativePath(rawPath);
                changes.add(new GeneratedFileChange(safePath, content, contentType));
                toolCalls.add(Map.of("tool", "write_file", "path", safePath));
            }

            int totalTokens = extractTokensUsed(root, rawJson);
            return new AiGenerationResult(assistantReply, changes, toolCalls, totalTokens, model);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed to parse Gemini response: {}", ex.getMessage());
            throw new BadRequestException("Gemini returned an unexpected output format. Please try again.");
        }
    }

    private int extractTokensUsed(JsonNode root, String fallbackText) {
        JsonNode usage = root.path("usageMetadata");
        int total = usage.path("totalTokenCount").asInt(0);
        if (total > 0) {
            return total;
        }
        int promptTokens = usage.path("promptTokenCount").asInt(0);
        int candidateTokens = usage.path("candidatesTokenCount").asInt(0);
        if (promptTokens + candidateTokens > 0) {
            return promptTokens + candidateTokens;
        }
        return Math.max(100, fallbackText.length() / 4);
    }

    private void handleHttpError(int statusCode, String model) {
        if (statusCode >= 200 && statusCode < 300) {
            return;
        }
        log.warn("Gemini API returned HTTP {} for model={}", statusCode, model);
        if (statusCode == 400) {
            throw new BadRequestException("Gemini rejected the request. Check LLM_MODEL and prompt content.");
        }
        if (statusCode == 401 || statusCode == 403) {
            throw new BadRequestException("Gemini API key was rejected. Verify GEMINI_API_KEY / LLM_API_KEY.");
        }
        if (statusCode == 404) {
            throw new BadRequestException("Gemini model '" + model + "' was not found. Try LLM_MODEL=gemini-2.5-flash.");
        }
        if (statusCode == 429) {
            throw new QuotaExceededException("Gemini API rate limit or quota exceeded. Please wait and try again.");
        }
        throw new BadRequestException("Gemini API returned HTTP " + statusCode + ". Please try again.");
    }

    private String normalizeBaseUrl(String configured) {
        if (configured == null || configured.isBlank()) {
            return DEFAULT_BASE_URL;
        }
        return configured.trim().replaceAll("/+$", "");
    }

    private String resolveModel(String configured) {
        if (configured == null || configured.isBlank() || "mock-builder-v1".equalsIgnoreCase(configured.trim())) {
            return DEFAULT_MODEL;
        }
        return configured.trim();
    }

    private String stripCodeFence(String text) {
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return text.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return text;
    }
}
