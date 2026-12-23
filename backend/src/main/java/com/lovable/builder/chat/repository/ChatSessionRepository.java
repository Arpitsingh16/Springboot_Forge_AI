package com.lovable.builder.chat.repository;

import com.lovable.builder.chat.entity.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {
    List<ChatSession> findAllByProjectIdAndDeletedAtIsNullOrderByUpdatedAtDesc(Long projectId);

    Optional<ChatSession> findByIdAndProjectIdAndDeletedAtIsNull(Long id, Long projectId);
}
