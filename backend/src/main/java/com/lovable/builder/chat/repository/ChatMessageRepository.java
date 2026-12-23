package com.lovable.builder.chat.repository;

import com.lovable.builder.chat.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findAllByChatSessionIdOrderByCreatedAtAsc(Long chatSessionId);
}
