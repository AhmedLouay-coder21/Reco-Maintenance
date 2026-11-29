package com.Reco.backend;

import com.Reco.backend.model.Role;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.RecommendationCacheRepository;
import com.Reco.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MR-15 / TC-05 and TC-06: profile and recommendation reads are limited to
 * the caller's own id, unless the caller is an administrator.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.flyway.enabled=false"
})
@Transactional
class ProfileAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecommendationCacheRepository recommendationCacheRepository;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = saveUser("alice", "alice@example.com", Role.CUSTOMER);
        bob = saveUser("bob", "bob@example.com", Role.CUSTOMER);
        saveUser("admin", "admin@example.com", Role.ADMIN);
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "CUSTOMER")
    void customerCanReadOwnProfile() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}", alice.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "CUSTOMER")
    void customerCannotReadAnotherProfile() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}", bob.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void adminCanReadAnotherProfile() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}", bob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("bob@example.com"));
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "CUSTOMER")
    void customerCanReadOwnRecommendations() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}/recommendations", alice.getId()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "CUSTOMER")
    void customerCannotReadAnotherUsersRecommendations() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}/recommendations", bob.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        assertThat(recommendationCacheRepository.findAllByUser(bob)).isEmpty();
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void adminCanReadAnotherUsersRecommendations() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}/recommendations", bob.getId()))
                .andExpect(status().isOk());
    }

    private User saveUser(String username, String email, Role role) {
        return userRepository.save(User.builder()
                .firstName(username)
                .lastName("Test")
                .username(username)
                .email(email)
                .passwordHash("$2a$10$notarealhashnotarealhashnotarealhashnotarealhash")
                .role(role)
                .build());
    }
}
