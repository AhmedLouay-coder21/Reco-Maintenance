package com.Reco.backend.chat.model;

import com.Reco.backend.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * CR-03: a tool call proposed by the assistant. State-changing calls are
 * stored here until the customer explicitly confirms them.
 */
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
@Table(name = "chat_actions")
@Getter
@Setter
public class ChatAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private ChatSession session;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 40)
    private String tool;

    @Column(name = "arguments_json", nullable = false, columnDefinition = "text")
    private String argumentsJson;

    @Column(nullable = false, columnDefinition = "text")
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ChatActionStatus status;

    @Column(name = "result_summary", columnDefinition = "text")
    private String resultSummary;

    @Column(name = "related_entity_type", length = 30)
    private String relatedEntityType;

    @Column(name = "related_entity_id")
    private Long relatedEntityId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 64)
    private String idempotencyKey;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
