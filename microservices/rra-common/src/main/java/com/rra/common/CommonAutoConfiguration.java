package com.rra.common;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * Auto-registers every shared {@code com.rra.common} bean (JWT verifier,
 * auth filter, current-user resolver, correlation-id filter) in any service
 * that depends on {@code rra-common}. Services need no
 * {@code @ComponentScan} change: this auto-configuration is loaded from
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 *
 * <p>Servlet-only: skipped for reactive apps (api-gateway) and for the
 * registry (eureka-server), which do not depend on this module anyway.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ComponentScan("com.rra.common")
public class CommonAutoConfiguration {
}
