package com.rra.audit.logging;

import jakarta.servlet.http.HttpServletRequest;

import com.rra.audit.service.AuditLogService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditLogAspect {

    private final AuditLogService auditLogService;
    private final HttpServletRequest request;

    public AuditLogAspect(AuditLogService auditLogService, HttpServletRequest request) {
        this.auditLogService = auditLogService;
        this.request = request;
    }

    @Around("within(com.rra.audit.controller..*) && execution(public * *(..))")
    public Object recordControllerRequest(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        int status = 200;
        String outcome = "SUCCESS";
        try {
            Object result = joinPoint.proceed();
            if (result instanceof ResponseEntity<?> response) status = response.getStatusCode().value();
            return result;
        } catch (Throwable failure) {
            status = 500;
            outcome = "FAILURE";
            throw failure;
        } finally {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String actor = authentication == null ? null : authentication.getName();
            String action = joinPoint.getSignature().getName();
            String details = outcome + " controller=" + joinPoint.getSignature().toShortString();
            auditLogService.log(actor, action, request.getRequestURI(), request.getMethod(),
                    request.getRemoteAddr(), request.getHeader("User-Agent"), status, details,
                    (System.nanoTime() - start) / 1_000_000);
        }
    }
}