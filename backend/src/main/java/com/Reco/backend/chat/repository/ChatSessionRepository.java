package com.Reco.backend.chat.repository;

import com.Reco.backend.chat.model.ChatSession;
import com.Reco.backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {

    Optional<ChatSession> findByIdAndUser(Long id, User user);

    List<ChatSession> findByUserOrderByUpdatedAtDesc(User user);
}
