package com.Reco.backend.chat.repository;

import com.Reco.backend.chat.model.ChatAction;
import com.Reco.backend.chat.model.ChatActionStatus;
import com.Reco.backend.chat.model.ChatSession;
import com.Reco.backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ChatActionRepository extends JpaRepository<ChatAction, Long> {

    Optional<ChatAction> findByIdAndSession_User(Long id, User user);

    List<ChatAction> findBySessionAndStatus(ChatSession session, ChatActionStatus status);

    List<ChatAction> findByStatusAndExpiresAtBefore(ChatActionStatus status, Instant now);

    List<ChatAction> findByUserAndStatus(User user, ChatActionStatus status);
}
