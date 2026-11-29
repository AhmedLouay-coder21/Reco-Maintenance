package com.Reco.backend.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * MR-21: one entry per (customer, product). An entry is WAITING until the
 * product is back in stock, then NOTIFIED after exactly one notice is sent.
 */
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity
@Table(name = "waiting_list_entries", uniqueConstraints = @UniqueConstraint(
        name = "uk_waitlist_user_product", columnNames = {"user_id", "product_id"}))
@Getter
@Setter
public class WaitingListEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private WaitingListStatus status = WaitingListStatus.WAITING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "notified_at")
    private Instant notifiedAt;
}
