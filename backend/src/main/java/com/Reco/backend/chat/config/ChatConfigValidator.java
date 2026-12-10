package com.Reco.backend.chat.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** CR-03: a real model provider is useless (and unsafe) without endpoint and key. */
@Component
public class ChatConfigValidator {

    @Value("${app.chat.provider:mock}")
    private String provider;

    @Value("${app.chat.base-url:}")
    private String baseUrl;

    @Value("${app.chat.api-key:}")
    private String apiKey;

    @PostConstruct
    public void validate() {
        if ("http".equalsIgnoreCase(provider)
                && (baseUrl == null || baseUrl.isBlank() || apiKey == null || apiKey.isBlank())) {
            throw new IllegalStateException(
                    "app.chat.provider=http requires RECO_CHAT_BASE_URL and RECO_CHAT_API_KEY");
        }
    }
}
