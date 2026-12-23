package com.lovable.builder.chat.controller;

import com.lovable.builder.chat.dto.ChatMessageResponse;
import com.lovable.builder.chat.dto.ChatSessionResponse;
import com.lovable.builder.chat.dto.ChatTurnResponse;
import com.lovable.builder.chat.dto.CreateChatSessionRequest;
import com.lovable.builder.chat.dto.SendChatMessageRequest;
import com.lovable.builder.chat.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/chats")
@RequiredArgsConstructor
@Tag(name = "AI Chat", description = "AI website-generation chat sessions and message history")
public class ChatController {

    private final ChatService chatService;

    @GetMapping
    @Operation(summary = "List chat sessions for a project (any member)")
    public ResponseEntity<List<ChatSessionResponse>> listSessions(@PathVariable Long projectId) {
        return ResponseEntity.ok(chatService.listSessions(projectId));
    }

    @PostMapping
    @Operation(summary = "Create a new chat session (OWNER or EDITOR only)")
    public ResponseEntity<ChatSessionResponse> createSession(@PathVariable Long projectId,
                                                             @RequestBody @Valid CreateChatSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatService.createSession(projectId, request));
    }

    @GetMapping("/{sessionId}/messages")
    @Operation(summary = "List messages for a chat session (any member)")
    public ResponseEntity<List<ChatMessageResponse>> listMessages(@PathVariable Long projectId,
                                                                  @PathVariable Long sessionId) {
        return ResponseEntity.ok(chatService.listMessages(projectId, sessionId));
    }

    @PostMapping("/{sessionId}/messages")
    @Operation(summary = "Send a prompt to generate/update project files (OWNER or EDITOR only)")
    public ResponseEntity<ChatTurnResponse> sendMessage(@PathVariable Long projectId,
                                                        @PathVariable Long sessionId,
                                                        @RequestBody @Valid SendChatMessageRequest request) {
        return ResponseEntity.ok(chatService.sendMessage(projectId, sessionId, request));
    }
}
