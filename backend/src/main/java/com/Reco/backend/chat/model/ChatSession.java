package com.Reco.backend.chat.model;

import com.Reco.backend.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** CR-03: a conversation belongs to exactly one customer. */
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
@Table(name = "chat_sessions")
@Getter
@Setter
public class ChatSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Small JSON object holding the checkout draft (e.g. a discount code). */
    @Column(name = "context_json", columnDefinition = "text")
    private String contextJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
