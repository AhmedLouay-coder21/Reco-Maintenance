package com.Reco.backend.config;

import com.Reco.backend.model.Role;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeedTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private Seed createSeed(String envPassword) {
        Seed seed = new Seed(userRepository, passwordEncoder);
        ReflectionTestUtils.setField(seed, "adminPassword", envPassword);
        return seed;
    }

    @Test
    void seedsAdminWithEnvPasswordOnEmptyDatabase() {
        when(userRepository.count()).thenReturn(0L);
        Seed seed = createSeed("StrongEnvPass!123");

        seed.run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("admin@admin.com");
        assertThat(saved.getRole()).isEqualTo(Role.ADMIN);
        assertThat(passwordEncoder.matches("StrongEnvPass!123", saved.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("123456789", saved.getPasswordHash())).isFalse();
    }

    @Test
    void skipsSeedingOnEmptyDatabaseWhenEnvPasswordMissing() {
        when(userRepository.count()).thenReturn(0L);
        Seed seed = createSeed("");

        seed.run();

        verify(userRepository, never()).save(any());
    }

    @Test
    void rotatesExistingAdminPasswordIfStillLegacyDefault() {
        User legacyAdmin = User.builder()
                .email("admin@admin.com")
                .role(Role.ADMIN)
                .passwordHash(passwordEncoder.encode("123456789"))
                .build();
        when(userRepository.count()).thenReturn(1L);
        when(userRepository.findAllByRole(Role.ADMIN)).thenReturn(List.of(legacyAdmin));

        Seed seed = createSeed("RotatedAdminPass!456");
        seed.run();

        verify(userRepository).save(legacyAdmin);
        assertThat(passwordEncoder.matches("RotatedAdminPass!456", legacyAdmin.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("123456789", legacyAdmin.getPasswordHash())).isFalse();
    }

    @Test
    void preservesAdminPasswordAlreadyChangedByAdministrator() {
        User customizedAdmin = User.builder()
                .email("admin@admin.com")
                .role(Role.ADMIN)
                .passwordHash(passwordEncoder.encode("CustomAdminSecret!789"))
                .build();
        when(userRepository.count()).thenReturn(1L);
        when(userRepository.findAllByRole(Role.ADMIN)).thenReturn(List.of(customizedAdmin));

        Seed seed = createSeed("RotatedAdminPass!456");
        seed.run();

        verify(userRepository, never()).save(any());
        assertThat(passwordEncoder.matches("CustomAdminSecret!789", customizedAdmin.getPasswordHash())).isTrue();
    }
}

