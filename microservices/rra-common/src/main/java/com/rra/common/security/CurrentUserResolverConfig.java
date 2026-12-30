package com.rra.common.security;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the shared {@link CurrentUserArgumentResolver} with Spring MVC.
 * Services that consume {@code rra-common} import this config (or scan
 * {@code com.rra.common}) so {@link CurrentUser} parameters keep resolving
 * after the per-service resolver copies are removed.
 */
@Configuration
public class CurrentUserResolverConfig implements WebMvcConfigurer {

    private final CurrentUserArgumentResolver currentUserArgumentResolver;

    public CurrentUserResolverConfig(CurrentUserArgumentResolver currentUserArgumentResolver) {
        this.currentUserArgumentResolver = currentUserArgumentResolver;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserArgumentResolver);
    }
}
