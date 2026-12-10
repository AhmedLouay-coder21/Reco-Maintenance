package com.Reco.backend.chat.dto.response;

public record ChatActionResultResponse(Long actionId, String status, String summary, String details,
                                       String relatedEntityType, Long relatedEntityId) {
}
