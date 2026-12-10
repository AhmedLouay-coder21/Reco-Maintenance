package com.Reco.backend.chat.tool;

import java.util.List;

/**
 * summary: plain text shown on the confirmation card.
 * details: result fed back to the model and shown after execution.
 */
public record ToolResult(String summary, String details, String relatedEntityType,
                         Long relatedEntityId, List<Long> sourceIds) {

    public static ToolResult read(String details, List<Long> sourceIds) {
        return new ToolResult(details, details, null, null, sourceIds);
    }

    public static ToolResult write(String summary, String details, String type, Long id) {
        return new ToolResult(summary, details, type, id, List.of());
    }
}
