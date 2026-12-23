package com.lovable.builder.chat.service.impl;

import com.lovable.builder.chat.ai.AiGenerationResult;
import com.lovable.builder.chat.ai.AiProviderPort;
import com.lovable.builder.chat.ai.GeneratedFileChange;
import com.lovable.builder.chat.dto.ChatMessageResponse;
import com.lovable.builder.chat.dto.ChatSessionResponse;
import com.lovable.builder.chat.dto.ChatTurnResponse;
import com.lovable.builder.chat.dto.CreateChatSessionRequest;
import com.lovable.builder.chat.dto.SendChatMessageRequest;
import com.lovable.builder.chat.entity.ChatMessage;
import com.lovable.builder.chat.entity.ChatSession;
import com.lovable.builder.chat.entity.MessageRole;
import com.lovable.builder.chat.repository.ChatMessageRepository;
import com.lovable.builder.chat.repository.ChatSessionRepository;
import com.lovable.builder.chat.service.ChatService;
import com.lovable.builder.common.error.ResourceNotFoundException;
import com.lovable.builder.file.dto.FileWriteRequest;
import com.lovable.builder.file.entity.ProjectFile;
import com.lovable.builder.file.repository.ProjectFileRepository;
import com.lovable.builder.file.service.FileService;
import com.lovable.builder.file.storage.FileStoragePort;
import com.lovable.builder.project.entity.Project;
import com.lovable.builder.project.service.ProjectAccessService;
import com.lovable.builder.security.CurrentUserService;
import com.lovable.builder.usage.entity.UsageLog;
import com.lovable.builder.usage.repository.UsageLogRepository;
import com.lovable.builder.usage.service.QuotaService;
import com.lovable.builder.user.entity.User;
import com.lovable.builder.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ProjectFileRepository projectFileRepository;
    private final UsageLogRepository usageLogRepository;
    private final UserRepository userRepository;
    private final ProjectAccessService projectAccessService;
    private final CurrentUserService currentUserService;
    private final QuotaService quotaService;
    private final AiProviderPort aiProviderPort;
    private final FileService fileService;
    private final FileStoragePort fileStoragePort;

    @Override
    @Transactional(readOnly = true)
    public List<ChatSessionResponse> listSessions(Long projectId) {
        projectAccessService.requireMemberProject(projectId);
        return chatSessionRepository.findAllByProjectIdAndDeletedAtIsNullOrderByUpdatedAtDesc(projectId).stream()
                .map(this::toSessionResponse)
                .toList();
    }

    @Override
    @Transactional
    public ChatSessionResponse createSession(Long projectId, CreateChatSessionRequest request) {
        Project project = projectAccessService.requireEditableProject(projectId);
        Long userId = currentUserService.getCurrentUserId();
        User user = userRepository.getReferenceById(userId);

        ChatSession session = ChatSession.builder()
                .project(project)
                .user(user)
                .title(request.title().trim())
                .build();
        session = chatSessionRepository.save(session);
        return toSessionResponse(session);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> listMessages(Long projectId, Long sessionId) {
        projectAccessService.requireMemberProject(projectId);
        ChatSession session = chatSessionRepository.findByIdAndProjectIdAndDeletedAtIsNull(sessionId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("ChatSession", sessionId.toString()));
        return chatMessageRepository.findAllByChatSessionIdOrderByCreatedAtAsc(session.getId()).stream()
                .map(this::toMessageResponse)
                .toList();
    }

    @Override
    @Transactional
    public ChatTurnResponse sendMessage(Long projectId, Long sessionId, SendChatMessageRequest request) {
        Project project = projectAccessService.requireEditableProject(projectId);
        Long userId = currentUserService.getCurrentUserId();
        quotaService.assertCanConsumeTokens(userId);

        ChatSession session = chatSessionRepository.findByIdAndProjectIdAndDeletedAtIsNull(sessionId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("ChatSession", sessionId.toString()));

        ChatMessage userMessage = chatMessageRepository.save(ChatMessage.builder()
                .chatSession(session)
                .role(MessageRole.USER)
                .content(request.content().trim())
                .tokensUsed(0)
                .build());

        Map<String, String> existingFiles = new LinkedHashMap<>();
        for (ProjectFile pf : projectFileRepository.findAllByProjectIdOrderByPathAsc(projectId)) {
            try {
                existingFiles.put(pf.getPath(), fileStoragePort.readTextFile(pf.getStorageKey()));
            } catch (RuntimeException ignored) {
                existingFiles.put(pf.getPath(), "");
            }
        }

        long startedNs = System.nanoTime();
        AiGenerationResult result = aiProviderPort.generate(project.getName(), request.content().trim(), existingFiles);
        int durationMs = (int) ((System.nanoTime() - startedNs) / 1_000_000L);

        List<String> updatedFiles = new ArrayList<>();
        for (GeneratedFileChange change : result.fileChanges()) {
            fileService.writeFile(projectId, change.path(), new FileWriteRequest(change.content(), change.contentType()));
            updatedFiles.add(change.path());
        }

        ChatMessage assistantMessage = chatMessageRepository.save(ChatMessage.builder()
                .chatSession(session)
                .role(MessageRole.ASSISTANT)
                .content(result.assistantReply())
                .toolCalls(result.toolCalls())
                .tokensUsed(result.tokensUsed())
                .build());

        User userRef = userRepository.getReferenceById(userId);
        usageLogRepository.save(UsageLog.builder()
                .user(userRef)
                .project(project)
                .action("AI_GENERATE")
                .tokensUsed(result.tokensUsed())
                .durationMs(durationMs)
                .metadata(Map.of(
                        "model", result.modelUsed(),
                        "sessionId", sessionId,
                        "filesUpdated", updatedFiles.size()
                ))
                .build());

        return new ChatTurnResponse(
                toMessageResponse(userMessage),
                toMessageResponse(assistantMessage),
                updatedFiles
        );
    }

    private ChatSessionResponse toSessionResponse(ChatSession session) {
        return new ChatSessionResponse(
                session.getId(),
                session.getProject().getId(),
                session.getTitle(),
                session.getCreatedAt(),
                session.getUpdatedAt()
        );
    }

    private ChatMessageResponse toMessageResponse(ChatMessage message) {
        return new ChatMessageResponse(
                message.getId(),
                message.getRole(),
                message.getContent(),
                message.getToolCalls(),
                message.getTokensUsed(),
                message.getCreatedAt()
        );
    }
}
