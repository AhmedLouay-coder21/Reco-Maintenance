package com.Reco.backend.dto.response;

import com.Reco.backend.model.WaitingListStatus;

import java.time.Instant;

public record WaitingListEntryResponse(
        Long id,
        Long userId,
        Long productId,
        String productName,
        WaitingListStatus status,
        Instant createdAt,
        Instant notifiedAt
) {
}
