package com.lovable.builder.chat.dto;

import com.lovable.builder.chat.entity.MessageRole;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ChatMessageResponse(
        Long id,
        MessageRole role,
        String content,
        List<Map<String, Object>> toolCalls,
        Integer tokensUsed,
        Instant createdAt
) {
}
