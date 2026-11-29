package com.Reco.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionProfileTest {

    @Test
    void defaultPropertiesRequireJwtSecretWithoutHardcodedKey() throws IOException {
        Properties props = new Properties();
        props.load(new ClassPathResource("application.properties").getInputStream());

        assertThat(props.getProperty("security.jwt.secret.key")).isEqualTo("${JWT_SECRET}");
        assertThat(props.getProperty("app.cors.allowed-origins")).isEqualTo("${CORS_ALLOWED_ORIGINS:http://localhost:3000}");
    }

    @Test
    void productionProfileRequiresExternalDbCredentialsAndCorsAndDisablesSqlLogging() throws IOException {
        Properties props = new Properties();
        props.load(new ClassPathResource("application-prod.properties").getInputStream());

        assertThat(props.getProperty("spring.datasource.url")).isEqualTo("${DB_URL}");
        assertThat(props.getProperty("spring.datasource.username")).isEqualTo("${DB_USERNAME}");
        assertThat(props.getProperty("spring.datasource.password")).isEqualTo("${DB_PASSWORD}");
        assertThat(props.getProperty("app.cors.allowed-origins")).isEqualTo("${CORS_ALLOWED_ORIGINS}");
        assertThat(props.getProperty("spring.jpa.show-sql")).isEqualTo("false");
        assertThat(props.getProperty("spring.jpa.properties.hibernate.format_sql")).isEqualTo("false");
        assertThat(props.getProperty("logging.level.org.hibernate.SQL")).isEqualTo("WARN");
    }
}

