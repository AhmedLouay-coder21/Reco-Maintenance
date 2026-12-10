package com.Reco.backend.chat.dto.response;

import java.time.Instant;

public record ChatActionResponse(Long id, String tool, String summary, String status, Instant expiresAt,
                                 String idempotencyKey) {
}
