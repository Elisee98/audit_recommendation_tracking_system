package com.rra.audit.config;

import java.time.Duration;

import com.rra.common.http.CorrelationIdRequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Shared outbound HTTP client for inter-service calls.
 *
 * <p>Connect and read timeouts are mandatory: without them a single slow or
 * hung peer (auth-service, evidence-service, notification-service) would pin the
 * calling request thread indefinitely and cascade into pool exhaustion. Timeouts
 * are externalised so deployments can tune them without a code change.
 */
@Configuration
public class AppConfig {

    @Bean
    @LoadBalanced
    public RestTemplate restTemplate(RestTemplateBuilder builder,
                                     @Value("${http.client.connect-timeout-ms:3000}") long connectTimeoutMs,
                                     @Value("${http.client.read-timeout-ms:5000}") long readTimeoutMs) {
        return builder
                .setConnectTimeout(Duration.ofMillis(connectTimeoutMs))
                .setReadTimeout(Duration.ofMillis(readTimeoutMs))
                .additionalInterceptors(new CorrelationIdRequestInterceptor())
                .build();
    }
}