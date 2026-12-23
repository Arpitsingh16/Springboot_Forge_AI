package com.lovable.builder.chat.service;

import com.lovable.builder.chat.dto.ChatMessageResponse;
import com.lovable.builder.chat.dto.ChatSessionResponse;
import com.lovable.builder.chat.dto.ChatTurnResponse;
import com.lovable.builder.chat.dto.CreateChatSessionRequest;
import com.lovable.builder.chat.dto.SendChatMessageRequest;

import java.util.List;

public interface ChatService {
    List<ChatSessionResponse> listSessions(Long projectId);

    ChatSessionResponse createSession(Long projectId, CreateChatSessionRequest request);

    List<ChatMessageResponse> listMessages(Long projectId, Long sessionId);

    ChatTurnResponse sendMessage(Long projectId, Long sessionId, SendChatMessageRequest request);
}
