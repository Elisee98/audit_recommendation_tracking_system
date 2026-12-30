package com.rra.auth.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.rra.auth.model.IaAuthorityDelegation;
import com.rra.auth.model.User;
import com.rra.auth.repository.IaAuthorityDelegationRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class IaDelegationController {
    private static final String IA_DISPATCH = "IA_DISPATCH";
    private static final Set<User.Role> ELIGIBLE = Set.of(User.Role.INTERNAL_AUDITOR, User.Role.QMS_AUDITOR);
    private final IaAuthorityDelegationRepository delegations;
    private final UserRepository users;
    public IaDelegationController(IaAuthorityDelegationRepository delegations, UserRepository users) {
        this.delegations = delegations; this.users = users;
    }
    @GetMapping("/api/ia-delegations")
    public ResponseEntity<?> list(@CurrentUser User actor) {
        if (actor.getRole() != User.Role.DIRECTOR_IA) return ResponseEntity.status(403).build();
        return ResponseEntity.ok(delegations.findByActiveTrue().stream().filter(d -> IA_DISPATCH.equals(d.getAuthority()))
                .filter(d -> d.getValidUntil() == null || d.getValidUntil().isAfter(LocalDateTime.now()))
                .map(d -> Map.of("id", d.getId(), "delegateEmail", d.getDelegateEmail(), "authority", d.getAuthority(),
                        "grantedBy", d.getGrantedBy(), "grantedAt", d.getGrantedAt().toString(), "active", d.isActive(),
                        "validUntil", d.getValidUntil() == null ? "" : d.getValidUntil().toString())).collect(Collectors.toList()));
    }
    @PostMapping("/api/ia-delegations")
    public ResponseEntity<?> grant(@RequestBody Map<String,String> body, @CurrentUser User actor) {
        if (actor.getRole() != User.Role.DIRECTOR_IA) return ResponseEntity.status(403).build();
        if (!IA_DISPATCH.equals(body.get("authority"))) return ResponseEntity.badRequest().body(Map.of("message", "Unsupported IA authority"));
        User target = users.findByEmailIgnoreCase(body.getOrDefault("delegateEmail", "")).orElse(null);
        if (target == null || Boolean.TRUE.equals(target.getIsDeleted()) || !ELIGIBLE.contains(target.getRole()))
            return ResponseEntity.badRequest().body(Map.of("message", "Delegate must be an active auditor"));
        IaAuthorityDelegation d = new IaAuthorityDelegation(); d.setDelegateEmail(target.getEmail()); d.setAuthority(IA_DISPATCH);
        d.setGrantedBy(actor.getEmail());
        String until = body.get("validUntil"); if (until != null && !until.isBlank()) d.setValidUntil(LocalDateTime.parse(until));
        return ResponseEntity.ok(delegations.save(d));
    }
    @DeleteMapping("/api/ia-delegations/{id}")
    public ResponseEntity<?> revoke(@PathVariable Long id, @CurrentUser User actor) {
        if (actor.getRole() != User.Role.DIRECTOR_IA) return ResponseEntity.status(403).build();
        return delegations.findById(id).map(d -> { d.setActive(false); delegations.save(d); return ResponseEntity.noContent().build(); })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
    @GetMapping("/api/users/service/delegations/{email}/{authority}")
    public ResponseEntity<Boolean> active(@PathVariable String email, @PathVariable String authority, @CurrentUser User actor) {
        // Self-check (auditor asking about their own delegation) OR any authenticated
        // service-to-service lookup: audit-service forwards the caller's JWT when
        // verifying IA_DISPATCH during director dispatch. The JWT is verified by
        // JwtAuthFilter, so `actor` is always an authenticated user here.
        return ResponseEntity.ok(delegations.findActive(email, authority, LocalDateTime.now()).size() > 0);
    }
}
