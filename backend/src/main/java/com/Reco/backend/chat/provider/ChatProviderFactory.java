package com.Reco.backend.chat.provider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Selects the configured provider, mirroring RecommendationStrategyFactory. */
@Component
public class ChatProviderFactory {

    private final MockChatProvider mockProvider;
    private final HttpChatProvider httpProvider;

    @Value("${app.chat.provider:mock}")
    private String provider;

    public ChatProviderFactory(MockChatProvider mockProvider, HttpChatProvider httpProvider) {
        this.mockProvider = mockProvider;
        this.httpProvider = httpProvider;
    }

    public ChatProvider current() {
        return "http".equalsIgnoreCase(provider) ? httpProvider : mockProvider;
    }
}
