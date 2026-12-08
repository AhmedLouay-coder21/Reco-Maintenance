package com.Reco.backend.chat.provider;

import java.util.Map;

/** Either plain text, or one tool call with its arguments. Never both. */
public record ProviderReply(String text, String toolName, Map<String, Object> arguments) {

    public static ProviderReply text(String text) {
        return new ProviderReply(text, null, Map.of());
    }

    public static ProviderReply tool(String toolName, Map<String, Object> arguments) {
        return new ProviderReply(null, toolName, arguments);
    }
}
