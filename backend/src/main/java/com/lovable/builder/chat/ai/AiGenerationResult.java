package com.lovable.builder.chat.ai;

import java.util.List;
import java.util.Map;

public record AiGenerationResult(
        String assistantReply,
        List<GeneratedFileChange> fileChanges,
        List<Map<String, Object>> toolCalls,
        int tokensUsed,
        String modelUsed
) {
}
