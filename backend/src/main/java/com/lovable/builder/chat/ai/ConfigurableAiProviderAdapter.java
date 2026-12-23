package com.lovable.builder.chat.ai;

import com.lovable.builder.common.error.BadRequestException;
import com.lovable.builder.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ConfigurableAiProviderAdapter implements AiProviderPort {

    private final AppProperties appProperties;
    private final GeminiAiClient geminiAiClient;

    @Override
    public AiGenerationResult generate(String projectName, String prompt, List<String> existingPaths) {
        Map<String, String> emptyMap = new LinkedHashMap<>();
        if (existingPaths != null) {
            for (String path : existingPaths) {
                emptyMap.put(path, "");
            }
        }
        return generate(projectName, prompt, emptyMap);
    }

    @Override
    public AiGenerationResult generate(String projectName, String prompt, Map<String, String> existingFiles) {
        String provider = appProperties.getAi().getProvider();
        if ("gemini".equalsIgnoreCase(provider)) {
            return geminiAiClient.generate(appProperties.getAi(), projectName, prompt, existingFiles);
        }
        if (!"mock".equalsIgnoreCase(provider)) {
            throw new BadRequestException(
                    "Unsupported AI_PROVIDER '" + provider + "'. Use 'gemini' or 'mock'.");
        }
        return generateMock(projectName, prompt);
    }

    private AiGenerationResult generateMock(String projectName, String prompt) {
        String safeTitle = escapeHtml(projectName);
        String safePrompt = escapeHtml(prompt.length() > 300 ? prompt.substring(0, 300) + "..." : prompt);
        String model = appProperties.getAi().getModel();

        String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>%s</title>
                  <link rel="stylesheet" href="styles.css" />
                </head>
                <body>
                  <main class="container">
                    <span class="badge">Generated Preview</span>
                    <h1>%s</h1>
                    <p>Built from prompt: %s</p>
                    <button id="ctaBtn">Get Started</button>
                    <p id="status"></p>
                  </main>
                  <script src="app.js"></script>
                </body>
                </html>
                """.formatted(safeTitle, safeTitle, safePrompt);

        String css = """
                * { box-sizing: border-box; margin: 0; padding: 0; }
                body { font-family: system-ui, sans-serif; background: #0f172a; color: #f8fafc; display: grid; place-items: center; min-height: 100vh; }
                .container { max-width: 640px; padding: 2.5rem; border-radius: 1rem; background: #1e293b; border: 1px solid #334155; text-align: center; }
                .badge { display: inline-block; padding: 0.25rem 0.75rem; border-radius: 999px; background: #3b82f6; font-size: 0.75rem; font-weight: 600; margin-bottom: 1rem; }
                h1 { font-size: 2rem; margin-bottom: 0.75rem; }
                p { color: #cbd5e1; margin-bottom: 1.5rem; line-height: 1.6; }
                button { background: #6366f1; color: #fff; border: none; padding: 0.75rem 1.5rem; border-radius: 0.5rem; font-weight: 600; cursor: pointer; }
                """;

        String js = """
                document.getElementById('ctaBtn')?.addEventListener('click', () => {
                  const status = document.getElementById('status');
                  if (status) status.textContent = 'Interactive preview is active!';
                });
                """;

        List<GeneratedFileChange> files = List.of(
                new GeneratedFileChange("index.html", html, "text/html"),
                new GeneratedFileChange("styles.css", css, "text/css"),
                new GeneratedFileChange("app.js", js, "application/javascript")
        );

        List<Map<String, Object>> toolCalls = files.stream()
                .map(f -> Map.<String, Object>of("tool", "write_file", "path", f.path()))
                .toList();

        int estimatedTokens = Math.max(120, (prompt.length() + html.length()) / 4);
        String reply = "I generated a starter site for \"" + projectName
                + "\" and updated index.html, styles.css, and app.js based on your prompt. "
                + "(Running in mock AI mode; set AI_PROVIDER=gemini and GEMINI_API_KEY for real AI generation.)";

        return new AiGenerationResult(reply, files, toolCalls, estimatedTokens, model);
    }

    private String escapeHtml(String raw) {
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
