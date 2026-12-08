package com.Reco.backend.chat.controller;

import com.Reco.backend.chat.dto.request.ChatActionConfirmRequest;
import com.Reco.backend.chat.dto.request.ChatMessageRequest;
import com.Reco.backend.chat.dto.response.ChatActionResultResponse;
import com.Reco.backend.chat.dto.response.ChatMessageResponse;
import com.Reco.backend.chat.dto.response.ChatReplyResponse;
import com.Reco.backend.chat.service.ChatActionService;
import com.Reco.backend.chat.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** CR-03: chat is authenticated and every tool is customer-scoped. */
@Tag(name = "Chat", description = "AI shopping assistant with confirmed actions (CR-03)")
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final ChatActionService chatActionService;

    @Operation(summary = "Send a message; write tools return a pending action for confirmation")
    @PostMapping("/messages")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ChatReplyResponse> send(@Valid @RequestBody ChatMessageRequest request) {
        return ResponseEntity.ok(chatService.send(request.getSessionId(), request.getMessage()));
    }

    @Operation(summary = "Read the message history of one of the customer's sessions")
    @GetMapping("/sessions/{sessionId}/messages")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<ChatMessageResponse>> history(@PathVariable Long sessionId) {
        return ResponseEntity.ok(chatService.history(sessionId));
    }

    @Operation(summary = "Delete a chat session and its pending actions")
    @DeleteMapping("/sessions/{sessionId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> deleteSession(@PathVariable Long sessionId) {
        chatService.deleteSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Confirm a proposed action; the key is single-use")
    @PostMapping("/actions/{actionId}/confirm")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ChatActionResultResponse> confirm(@PathVariable Long actionId,
                                                             @Valid @RequestBody ChatActionConfirmRequest request) {
        return ResponseEntity.ok(chatActionService.confirm(actionId, request.getIdempotencyKey()));
    }

    @Operation(summary = "Discard a proposed action")
    @DeleteMapping("/actions/{actionId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> discard(@PathVariable Long actionId) {
        chatActionService.discard(actionId);
        return ResponseEntity.noContent().build();
    }
}
