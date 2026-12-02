package com.rra.report.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.rra.report.client.DepartmentResponseClient;
import com.rra.report.client.EvidenceClient;
import com.rra.report.client.UserLookupClient;
import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.DepartmentResponseProjection;
import com.rra.report.dto.EvidenceProjection;
import com.rra.report.exception.ReportExportDataUnavailableException;
import org.springframework.stereotype.Component;

@Component
public class ReportExportEnricher {

    private static final List<String> DEPARTMENT_HEAD_ROLES =
            List.of("COMMISSIONER", "ASSISTANT_COMMISSIONER");

    private final DepartmentResponseClient departmentResponseClient;
    private final EvidenceClient evidenceClient;
    private final UserLookupClient userLookupClient;

    public ReportExportEnricher(DepartmentResponseClient departmentResponseClient,
                                EvidenceClient evidenceClient,
                                UserLookupClient userLookupClient) {
        this.departmentResponseClient = departmentResponseClient;
        this.evidenceClient = evidenceClient;
        this.userLookupClient = userLookupClient;
    }

    public void enrich(List<AuditRecommendationProjection> recommendations, String authToken) {
        if (recommendations.isEmpty()) {
            return;
        }

        Map<String, String> departmentHeads = findDepartmentHeads(recommendations, authToken);
        Map<String, Optional<String>> auditorNames = new HashMap<>();
        for (AuditRecommendationProjection recommendation : recommendations) {
            if (recommendation.getId() == null) {
                throw new IllegalStateException("Cannot enrich report row without a recommendation ID.");
            }

            DepartmentResponseProjection response =
                    departmentResponseClient.findLatestByRecommendationId(recommendation.getId(), authToken);
            if (response != null) {
                recommendation.setDepartmentResponseComment(response.getComment());
                recommendation.setDepartmentResponseSubmittedAt(response.getSubmittedAt());
            }

            recommendation.setDateOfReception(latestEvidenceUpload(recommendation, authToken));
            recommendation.setDepartmentHeadNames(
                    departmentHeads.get(departmentKey(recommendation.getResponsibleDepartment())));
            recommendation.setAssignedAuditorNames(
                    findAuditorNames(recommendation.getAssignedAuditorEmails(), auditorNames, authToken));
        }
    }

    private Map<String, String> findDepartmentHeads(List<AuditRecommendationProjection> recommendations,
                                                    String authToken) {
        Set<String> departments = new HashSet<>();
        for (AuditRecommendationProjection recommendation : recommendations) {
            if (recommendation.getResponsibleDepartment() != null
                    && !recommendation.getResponsibleDepartment().isBlank()) {
                departments.add(departmentKey(recommendation.getResponsibleDepartment()));
            }
        }
        if (departments.isEmpty()) {
            return Map.of();
        }

        Map<String, LinkedHashSet<String>> namesByDepartment = new LinkedHashMap<>();
        for (String role : DEPARTMENT_HEAD_ROLES) {
            for (Map<String, Object> user : userLookupClient.findUsersByRoleForExport(role, authToken)) {
                String department = value(user.get("department"));
                String fullName = value(user.get("fullName"));
                String key = departmentKey(department);
                if (departments.contains(key) && !fullName.isBlank()) {
                    namesByDepartment.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(fullName);
                }
            }
        }

        Map<String, String> result = new HashMap<>();
        namesByDepartment.forEach((department, names) ->
                result.put(department, String.join(", ", names)));
        return result;
    }

    private String findAuditorNames(String assignedEmails,
                                   Map<String, Optional<String>> namesByEmail,
                                   String authToken) {
        if (assignedEmails == null || assignedEmails.isBlank()) {
            return "";
        }

        Set<String> names = new LinkedHashSet<>();
        for (String rawEmail : assignedEmails.split("[,;\\s]+")) {
            String email = rawEmail.trim();
            if (email.isEmpty()) {
                continue;
            }
            Optional<String> name = namesByEmail.computeIfAbsent(email, key -> {
                Map<String, Object> user = userLookupClient.findByEmailForExport(key, authToken);
                String fullName = user == null ? "" : value(user.get("fullName"));
                return fullName.isBlank() ? Optional.empty() : Optional.of(fullName);
            });
            name.ifPresent(names::add);
        }
        return String.join(", ", names);
    }

    private LocalDateTime latestEvidenceUpload(AuditRecommendationProjection recommendation, String authToken) {
        List<EvidenceProjection> evidence =
                evidenceClient.findByRecommendationId(recommendation.getId(), authToken);
        List<LocalDateTime> uploadTimes = new ArrayList<>();
        for (EvidenceProjection item : evidence) {
            String uploadedAt = item.getUploadedAt();
            if (uploadedAt != null && !uploadedAt.isBlank()) {
                uploadTimes.add(parseEvidenceDate(uploadedAt, recommendation.getId()));
            }
        }
        return uploadTimes.stream().max(LocalDateTime::compareTo).orElse(null);
    }

    private LocalDateTime parseEvidenceDate(String value, Long recommendationId) {
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException localDateTimeError) {
            try {
                return OffsetDateTime.parse(value).toLocalDateTime();
            } catch (DateTimeParseException offsetDateTimeError) {
                throw new ReportExportDataUnavailableException(
                        "Evidence for recommendation " + recommendationId + " has an invalid upload date.",
                        offsetDateTimeError);
            }
        }
    }

    private String departmentKey(String department) {
        return department == null ? "" : department.trim().toLowerCase(Locale.ROOT);
    }

    private String value(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}
