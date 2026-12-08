package com.Reco.backend.chat.provider;

import com.Reco.backend.chat.tool.ToolResult;

import java.util.List;

/**
 * Strategy for the assistant's language model. The mock implementation makes
 * the whole feature deterministic in tests and needs no API key.
 */
public interface ChatProvider {

    ProviderReply respond(String systemPrompt, String userMessage, List<ToolDefinition> tools);

    /** Turn a tool result into the final customer-facing text. */
    default String summarize(String toolName, ToolResult result) {
        return result.details();
    }
}
