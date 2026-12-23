package com.lovable.builder.chat.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiAiClientTest {

    private GeminiAiClient client;

    @BeforeEach
    void setUp() {
        client = new GeminiAiClient(new ObjectMapper());
    }

    @Test
    void rejectsMissingApiKeyWithoutLeakingSecrets() {
        AppProperties.Ai config = new AppProperties.Ai();
        config.setProvider("gemini");
        config.setApiKey("   ");

        assertThatThrownBy(() -> client.generate(config, "Portfolio", "Build my portfolio", Map.of()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("GEMINI_API_KEY");
    }

    @Test
    void buildsStructuredJsonRequestWithExistingFileContext() {
        Map<String, Object> payload = client.buildRequestPayload(
                "Portfolio",
                "Add a dark mode toggle",
                Map.of("index.html", "<h1>Hello</h1>")
        );

        assertThat(payload).containsKeys("system_instruction", "contents", "generationConfig");
        @SuppressWarnings("unchecked")
        Map<String, Object> genConfig = (Map<String, Object>) payload.get("generationConfig");
        assertThat(genConfig.get("responseMimeType")).isEqualTo("application/json");
        assertThat(genConfig).containsKey("responseSchema");
    }

    @Test
    void parsesValidGeminiStructuredResponseAndTokenUsage() {
        String apiResponse = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"assistantReply\\":\\"Built your portfolio\\",\\"files\\":[{\\"path\\":\\"index.html\\",\\"content\\":\\"<h1>My Portfolio</h1>\\",\\"contentType\\":\\"text/html\\"},{\\"path\\":\\"styles.css\\",\\"content\\":\\"body{margin:0}\\",\\"contentType\\":\\"text/css\\"}]}"
                          }
                        ]
                      }
                    }
                  ],
                  "usageMetadata": {
                    "promptTokenCount": 210,
                    "candidatesTokenCount": 490,
                    "totalTokenCount": 700
                  }
                }
                """;

        AiGenerationResult result = client.parseGeminiResponse(apiResponse, "gemini-2.5-flash");

        assertThat(result.assistantReply()).isEqualTo("Built your portfolio");
        assertThat(result.fileChanges()).hasSize(2);
        assertThat(result.fileChanges().get(0).path()).isEqualTo("index.html");
        assertThat(result.toolCalls()).hasSize(2);
        assertThat(result.tokensUsed()).isEqualTo(700);
        assertThat(result.modelUsed()).isEqualTo("gemini-2.5-flash");
    }

    @Test
    void rejectsUnsafeTraversalPathsFromModelOutput() {
        String malicious = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"assistantReply\\":\\"ok\\",\\"files\\":[{\\"path\\":\\"../evil.sh\\",\\"content\\":\\"rm -rf /\\",\\"contentType\\":\\"text/plain\\"}]}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """;

        assertThatThrownBy(() -> client.parseGeminiResponse(malicious, "gemini-2.5-flash"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("unsafe file path");
    }

    @Test
    void rejectsEmptyCandidates() {
        assertThatThrownBy(() -> client.parseGeminiResponse("{\"candidates\":[]}", "gemini-2.5-flash"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no generation candidates");
    }
}
