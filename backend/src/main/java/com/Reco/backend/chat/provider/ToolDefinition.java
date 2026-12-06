package com.Reco.backend.chat.provider;

import java.util.Map;

/** A tool offered to the model, with a strict JSON-schema-like parameter map. */
public record ToolDefinition(String name, String description, Map<String, Object> parameters) {
}
