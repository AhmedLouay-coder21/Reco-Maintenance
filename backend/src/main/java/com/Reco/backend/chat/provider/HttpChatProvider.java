package com.Reco.backend.chat.provider;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI-compatible chat-completions provider. Configured for the Gemini
 * OpenAI-compatibility endpoint by default, but works with any compatible API
 * (Groq, OpenRouter, ...). The key is server-side only; nothing here is exposed
 * to the browser or written to logs.
 */
@Component
public class HttpChatProvider implements ChatProvider {

    private static final Logger log = LoggerFactory.getLogger(HttpChatProvider.class);
    private static final String UNAVAILABLE =
            "The assistant is temporarily unavailable. Please try again in a moment.";
    private static final int MAX_ATTEMPTS = 2;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Value("${app.chat.api-key:}")
    private String apiKey;

    @Value("${app.chat.model:gemini-3.5-flash-lite}")
    private String model;

    public HttpChatProvider(@Value("${app.chat.base-url:https://generativelanguage.googleapis.com/v1beta/openai/}") String baseUrl,
                            @Value("${app.chat.timeout-ms:5000}") int timeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);
        String configuredBase = baseUrl == null || baseUrl.isBlank() ? "http://localhost" : baseUrl;
        this.restClient = RestClient.builder()
                .baseUrl(configuredBase)
                .requestFactory(requestFactory)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    @Override
    @SuppressWarnings("unchecked")
    public ProviderReply respond(String systemPrompt, String userMessage, List<ToolDefinition> tools) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));

        List<Map<String, Object>> toolDefinitions = tools.stream()
                .map(this::toOpenAiTool)
                .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("tools", toolDefinitions);
        body.put("tool_choice", "auto");

        // A transient upstream failure (timeout, 5xx, or a non-JSON error body) must
        // not bubble up as a raw converter error. Retry once, then degrade cleanly.
        Map<String, Object> response = null;
        RestClientException lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                response = restClient.post()
                        .uri("/chat/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                        .header("Authorization", "Bearer " + apiKey)
                        .body(body)
                        .retrieve()
                        .body(Map.class);
                lastError = null;
                break;
            } catch (RestClientException e) {
                lastError = e;
                log.warn("Chat provider attempt {}/{} failed: {}", attempt, MAX_ATTEMPTS, e.getMessage());
            }
        }
        if (lastError != null) {
            return ProviderReply.text(UNAVAILABLE);
        }

        if (response == null || response.get("choices") == null) {
            return ProviderReply.text("I could not get an answer right now. Please try again.");
        }

        List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
        if (choices.isEmpty()) {
            return ProviderReply.text("I could not get an answer right now. Please try again.");
        }
        Map<String, Object> choice = choices.get(0);
        Map<String, Object> message = (Map<String, Object>) choice.get("message");

        List<Map<String, Object>> toolCalls =
                (List<Map<String, Object>>) message.get("tool_calls");
        if (toolCalls != null && !toolCalls.isEmpty()) {
            Map<String, Object> function = (Map<String, Object>) toolCalls.get(0).get("function");
            String name = String.valueOf(function.get("name"));
            Map<String, Object> arguments = parseArguments(String.valueOf(function.get("arguments")));
            return ProviderReply.tool(name, arguments);
        }

        Object content = message.get("content");
        return ProviderReply.text(content == null ? "I am not sure — could you rephrase that?" : content.toString());
    }

    private Map<String, Object> parseArguments(String json) {
        try {
            Map<String, Object> parsed = objectMapper.readValue(json, new TypeReference<>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (Exception e) {
            return Map.of();
        }
    }

    private Map<String, Object> toOpenAiTool(ToolDefinition tool) {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", tool.name());
        function.put("description", tool.description());
        function.put("parameters", tool.parameters());
        return Map.of("type", "function", "function", function);
    }
}
