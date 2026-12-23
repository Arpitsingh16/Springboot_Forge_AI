package com.lovable.builder.chat.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public interface AiProviderPort {
    AiGenerationResult generate(String projectName, String prompt, List<String> existingPaths);

    default AiGenerationResult generate(String projectName, String prompt, Map<String, String> existingFiles) {
        return generate(projectName, prompt, new ArrayList<>(existingFiles.keySet()));
    }
}
