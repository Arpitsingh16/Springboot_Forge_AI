package com.lovable.builder.chat.dto;

import java.util.List;

public record ChatTurnResponse(
        ChatMessageResponse userMessage,
        ChatMessageResponse assistantMessage,
        List<String> updatedFiles
) {
}
