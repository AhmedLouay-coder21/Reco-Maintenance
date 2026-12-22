package com.Reco.backend.chat.service;

import com.Reco.backend.chat.dto.response.ChatActionResultResponse;
import com.Reco.backend.chat.model.*;
import com.Reco.backend.chat.repository.ChatActionRepository;
import com.Reco.backend.chat.repository.ChatMessageRepository;
import com.Reco.backend.chat.tool.ChatTool;
import com.Reco.backend.chat.tool.ChatToolRegistry;
import com.Reco.backend.chat.tool.ToolArgs;
import com.Reco.backend.chat.tool.ToolResult;
import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.ProductRepository;
import com.Reco.backend.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * CR-03: owns the pending-action lifecycle. No model output is ever executed
 * here without an explicit confirmation carrying the server-issued key.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ChatActionService {

    private final ChatActionRepository actionRepository;
    private final ChatMessageRepository messageRepository;
    private final ChatToolRegistry toolRegistry;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PlatformTransactionManager transactionManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.chat.confirmation-ttl-minutes:5}")
    private long ttlMinutes;

    public ChatAction propose(ChatSession session, User user, ChatTool tool, Map<String, Object> args) {
        ChatAction action = ChatAction.builder()
                .session(session)
                .user(user)
                .tool(tool.name())
                .argumentsJson(writeJson(args))
                .summary(describe(tool.name(), args))
                .status(ChatActionStatus.PENDING_CONFIRMATION)
                .idempotencyKey(UUID.randomUUID().toString())
                .expiresAt(Instant.now().plusSeconds(ttlMinutes * 60))
                .build();
        return actionRepository.save(action);
    }

    public ChatActionResultResponse confirm(Long actionId, String idempotencyKey) {
        User user = getCurrentUser();
        ChatAction action = actionRepository.findByIdAndSession_User(actionId, user)
                .orElseThrow(() -> new ResourceNotFoundException("Chat action not found"));

        if (action.getStatus() != ChatActionStatus.PENDING_CONFIRMATION) {
            return new ChatActionResultResponse(action.getId(), action.getStatus().name(),
                    action.getSummary(), "This action has already been handled.", null, null);
        }
        if (action.getExpiresAt().isBefore(Instant.now())) {
            action.setStatus(ChatActionStatus.EXPIRED);
            actionRepository.save(action);
            return new ChatActionResultResponse(action.getId(), ChatActionStatus.EXPIRED.name(),
                    action.getSummary(), "This confirmation expired. Please ask again.", null, null);
        }
        if (!action.getIdempotencyKey().equals(idempotencyKey)) {
            return new ChatActionResultResponse(action.getId(), ChatActionStatus.REJECTED.name(),
                    action.getSummary(), "Invalid confirmation key.", null, null);
        }

        try {
            // A failing service call must not mark this transaction rollback-only:
            // we still need to record FAILED and return a friendly result.
            TransactionTemplate execution = new TransactionTemplate(transactionManager);
            execution.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            ToolResult result = execution.execute(status -> {
                ChatTool tool = toolRegistry.get(action.getTool());
                Map<String, Object> args = readJson(action.getArgumentsJson());
                return tool.execute(args, user);
            });

            action.setStatus(ChatActionStatus.EXECUTED);
            action.setConfirmedAt(Instant.now());
            action.setResultSummary(result.details());
            action.setRelatedEntityType(result.relatedEntityType());
            action.setRelatedEntityId(result.relatedEntityId());
            actionRepository.save(action);
            saveAssistantMessage(action.getSession(), result.details());

            return new ChatActionResultResponse(action.getId(), ChatActionStatus.EXECUTED.name(),
                    action.getSummary(), result.details(),
                    result.relatedEntityType(), result.relatedEntityId());
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? "The action could not be completed." : e.getMessage();
            action.setStatus(ChatActionStatus.FAILED);
            action.setResultSummary(message);
            actionRepository.save(action);
            saveAssistantMessage(action.getSession(), "I couldn't complete that: " + message);
            return new ChatActionResultResponse(action.getId(), ChatActionStatus.FAILED.name(),
                    action.getSummary(), message, null, null);
        }
    }

    public void discard(Long actionId) {
        User user = getCurrentUser();
        ChatAction action = actionRepository.findByIdAndSession_User(actionId, user)
                .orElseThrow(() -> new ResourceNotFoundException("Chat action not found"));
        action.setStatus(ChatActionStatus.CANCELLED);
        actionRepository.save(action);
    }

    public void expireExpired() {
        actionRepository.findByStatusAndExpiresAtBefore(
                        ChatActionStatus.PENDING_CONFIRMATION, Instant.now())
                .forEach(action -> {
                    action.setStatus(ChatActionStatus.EXPIRED);
                    actionRepository.save(action);
                });
    }

    public void discardAll(ChatSession session) {
        actionRepository.deleteAll(actionRepository.findBySessionAndStatus(
                session, ChatActionStatus.PENDING_CONFIRMATION));
    }

    private void saveAssistantMessage(ChatSession session, String content) {
        messageRepository.save(ChatMessage.builder()
                .session(session)
                .role(ChatRole.ASSISTANT)
                .content(content)
                .build());
    }

    private String describe(String tool, Map<String, Object> args) {
        return switch (tool) {
            case "add_to_cart" -> "Add " + ToolArgs.quantity(args) + " × " + productName(args) + " to your cart";
            case "remove_from_cart" -> "Remove " + productName(args) + " from your cart";
            case "create_order" -> "Place a pending order from your cart";
            case "cancel_order" -> ToolArgs.id(args, "orderId") == null
                    ? "Cancel your newest pending order and return its stock"
                    : "Cancel order #" + ToolArgs.id(args, "orderId") + " and return its stock";
            case "join_waitlist" -> "Join the waiting list for " + productName(args);
            default -> "Run " + tool;
        };
    }

    private String productName(Map<String, Object> args) {
        Long id = ToolArgs.id(args, "productId");
        if (id != null) {
            return productRepository.findById(id)
                    .map(Product::getName)
                    .orElse("product #" + id);
        }
        String query = ToolArgs.text(args, "query");
        return query.isEmpty() ? "the selected product" : query;
    }

    private String writeJson(Map<String, Object> args) {
        try {
            return objectMapper.writeValueAsString(args);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> readJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}