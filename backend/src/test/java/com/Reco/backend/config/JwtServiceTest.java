package com.Reco.backend.config;

import com.Reco.backend.model.Role;
import com.Reco.backend.model.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static String randomBase64Secret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static JwtService serviceWithSecret(String secret) {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "SECRET_KEY", secret);
        ReflectionTestUtils.setField(service, "accessTokenExpiration", 900_000L);
        return service;
    }

    @Test
    void validateSecretKeyRejectsBlankSecret() {
        JwtService blankService = serviceWithSecret("   ");
        assertThatThrownBy(blankService::validateSecretKey)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rotatedKeyRejectsTokensSignedWithPreviousKey() {
        JwtService oldService = serviceWithSecret(randomBase64Secret());
        oldService.validateSecretKey();

        JwtService rotatedService = serviceWithSecret(randomBase64Secret());
        rotatedService.validateSecretKey();

        User user = User.builder()
                .email("admin@admin.com")
                .role(Role.ADMIN)
                .passwordHash("hash")
                .build();

        String oldToken = oldService.generateToken(Map.of("role", "ADMIN"), user);

        assertThat(oldService.isTokenValid(oldToken, user)).isTrue();
        assertThat(oldService.extractRole(oldToken)).isEqualTo("ADMIN");
        assertThatThrownBy(() -> rotatedService.extractUsername(oldToken))
                .isInstanceOf(JwtException.class);
    }
}

