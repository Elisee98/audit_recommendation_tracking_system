package com.rra.gateway;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class GatewayRouteContractTest {

    @Test
    void routesAllStageTwoContractDomains() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/application.properties")) {
            String configuration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(configuration.contains("Path=/api/backups/**"));
            assertTrue(configuration.contains("Path=/api/dashboard/**"));
            assertTrue(configuration.contains("Path=/api/supporting-files/**"));
            assertTrue(configuration.contains("Path=/api/admin/mail/**"));
            assertTrue(configuration.contains("RewritePath=/api/dashboard/"));
        }
    }

    @Test
    void routesDepartmentAuditorAndDelegationDomainsToAuthService() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/application.properties")) {
            String configuration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(configuration.contains("Path=/api/departments/**"));
            assertTrue(configuration.contains("Path=/api/ia-delegations/**"));
            assertTrue(configuration.contains("lb://auth-service"));
        }
    }

    @Test
    void deduplicatesCorsHeadersFromRoutedServices() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/application.properties")) {
            String configuration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(configuration.contains(
                    "DedupeResponseHeader=Access-Control-Allow-Credentials Access-Control-Allow-Origin RETAIN_UNIQUE"));
        }
    }
}
