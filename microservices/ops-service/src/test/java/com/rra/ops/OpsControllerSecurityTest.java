package com.rra.ops;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.rra.ops.controller.OpsController;
import com.rra.ops.logging.GlobalExceptionHandler;
import com.rra.common.security.CurrentUserArgumentResolver;
import com.rra.ops.security.OpsAccessPolicy;
import com.rra.ops.service.OpsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Proves the ADMIN-only rule on /api/ops platform endpoints: every endpoint
 * returns 403 for a non-ADMIN principal (and unauthenticated) and passes for
 * an ADMIN one, through the real access policy and exception handler.
 */
class OpsControllerSecurityTest {

    private MockMvc mockMvc;
    private OpsService opsService;

    @BeforeEach
    void setUp() {
        opsService = mock(OpsService.class);
        OpsController controller = new OpsController(opsService, new OpsAccessPolicy());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticate(String role) {
        GrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "user@rra.gov.rw", null, Collections.singleton(authority));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void departmentStaffCannotViewPlatformHealth() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/ops/health"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only ADMIN can manage backups"));
    }

    @Test
    void departmentStaffCannotViewServiceRegistry() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/ops/services"))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditorCannotViewPlatformHealth() throws Exception {
        authenticate("INTERNAL_AUDITOR");
        mockMvc.perform(get("/api/ops/health"))
                .andExpect(status().isForbidden());
    }

    @Test
    void directorCannotViewServiceRegistry() throws Exception {
        authenticate("DIRECTOR_IA");
        mockMvc.perform(get("/api/ops/services"))
                .andExpect(status().isForbidden());
    }

    @Test
    void noPrincipalCannotViewPlatformHealth() throws Exception {
        mockMvc.perform(get("/api/ops/health"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanViewPlatformHealth() throws Exception {
        authenticate("ADMIN");
        Map<String, Object> health = Map.of("status", "UP");
        when(opsService.platformHealth()).thenReturn(health);
        mockMvc.perform(get("/api/ops/health").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void adminCanViewServiceRegistry() throws Exception {
        authenticate("ADMIN");
        List<Map<String, Object>> registry = List.of(Map.of("service", "ops-service", "status", "UP"));
        when(opsService.serviceRegistry()).thenReturn(registry);
        mockMvc.perform(get("/api/ops/services").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].service").value("ops-service"));
    }
}