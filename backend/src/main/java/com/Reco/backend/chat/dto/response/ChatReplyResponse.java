package com.Reco.backend.chat.dto.response;

import java.time.Instant;
import java.util.List;

public record ChatReplyResponse(Long sessionId, Long messageId, String reply,
                                List<ChatSourceResponse> sources,
                                ChatActionResponse pendingAction, Instant createdAt) {
}
