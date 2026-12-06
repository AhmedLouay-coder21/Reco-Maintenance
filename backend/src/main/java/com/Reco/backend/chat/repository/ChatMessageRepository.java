package com.Reco.backend.chat.repository;

import com.Reco.backend.chat.model.ChatMessage;
import com.Reco.backend.chat.model.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findBySessionOrderByCreatedAtAscIdAsc(ChatSession session);

    void deleteBySession(ChatSession session);
}
