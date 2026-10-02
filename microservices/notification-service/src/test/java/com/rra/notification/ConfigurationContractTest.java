package com.rra.notification;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ConfigurationContractTest {

    @Test
    void configurationUsesExternalSecretsAndFlyway() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/application.properties")) {
            assertNotNull(stream);
            String configuration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(configuration.contains("changeme"));
            assertTrue(configuration.contains("spring.datasource.password=${DB_PASSWORD}"));
            assertTrue(configuration.contains("jwt.secret=${JWT_SECRET}"));
            assertTrue(configuration.contains("spring.flyway.enabled=${FLYWAY_ENABLED:true}"));
        }
    }
}
