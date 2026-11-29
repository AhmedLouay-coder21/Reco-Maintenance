package com.Reco.backend.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;

/**
 * MR-24: Flyway runs before Hibernate creates the tables, so V1 is a no-op on a
 * fresh database and Hibernate writes narrow enum CHECK constraints. Running
 * the same idempotent script here, after the EntityManagerFactory is ready,
 * widens those constraints on the very first start.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EnumCheckConstraintRunner implements CommandLineRunner {

    private static final String MIGRATION = "db/migration/V1__widen_enum_check_constraints.sql";

    private final DataSource dataSource;

    @Override
    public void run(String... args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String product = connection.getMetaData().getDatabaseProductName();
            if (product == null || !product.toLowerCase().contains("postgresql")) {
                log.info("Skipping enum CHECK widening on {}", product);
                return;
            }

            String sql;
            try (var in = new ClassPathResource(MIGRATION).getInputStream()) {
                sql = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
            log.info("Enum CHECK constraints widened for CANCELLED and WAITLIST");
        }
    }
}
