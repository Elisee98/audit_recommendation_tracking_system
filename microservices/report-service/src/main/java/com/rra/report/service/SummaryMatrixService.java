package com.rra.report.service;

import java.time.LocalDate;
import java.util.List;

import com.rra.report.client.AuditClient;
import com.rra.report.client.UserLookupClient;
import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.SummaryMatrixPeriod;
import com.rra.report.dto.SummaryMatrixResponse;
import com.rra.report.security.ReportAccessPolicy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Summary Matrix aggregation for a selectable reporting period.
 * Date rule: createdAt else uploadedAt, inclusive. Bucket rule reuses the
 * ReportService combined implementationStatus + workflowStatus vocabulary.
 */
@Service
public class SummaryMatrixService {

    private final AuditClient auditClient;
    private final UserLookupClient userLookupClient;
    private final ReportAccessPolicy accessPolicy;
    private final SummaryMatrixBuckets buckets;

    public SummaryMatrixService(AuditClient auditClient, UserLookupClient userLookupClient,
                                ReportAccessPolicy accessPolicy) {
        this.auditClient = auditClient;
        this.userLookupClient = userLookupClient;
        this.accessPolicy = accessPolicy;
        this.buckets = new SummaryMatrixBuckets();
    }

    public SummaryMatrixResponse build(LocalDate dateFrom, LocalDate dateTo,
                                       String userEmail, String authToken,
                                       String jwtDepartment) {
        accessPolicy.requireSummaryMatrixAccess();
        SummaryMatrixPeriod period = validatePeriod(dateFrom, dateTo);

        List<AuditRecommendationProjection> all = auditClient.fetchAll(authToken);
        List<AuditRecommendationProjection> inPeriod = buckets.filterByPeriod(all, period);

        boolean directorIa = accessPolicy.isDirectorIa();
        boolean qmsLeader = accessPolicy.isTeamLeaderQms();
        boolean unitLeader = accessPolicy.isUnitScopedLeader();

        String scope;
        List<AuditRecommendationProjection> scoped;
        if (directorIa) {
            scope = "ORGANIZATION";
            scoped = inPeriod;
        } else if (qmsLeader) {
            scope = "QMS";
            scoped = buckets.filterQms(inPeriod);
        } else if (unitLeader) {
            SummaryMatrixBuckets.TrustedUnit unit = buckets.resolveTrustedUnit(
                    userLookupClient.findByEmail(userEmail, authToken), jwtDepartment);
            scope = "UNIT:" + unit.unit();
            scoped = buckets.filterUnit(inPeriod, unit);
        } else {
            throw new AccessDeniedException("Summary Matrix requires Director IA, Unit Director or Team Leader QMS role");
        }

        List<AuditRecommendationProjection> deduped = buckets.dedupe(scoped);

        SummaryMatrixResponse response = new SummaryMatrixResponse();
        response.setPeriod(period);
        response.setScope(scope);

        if (directorIa) {
            response.setSections(List.of(
                    buckets.section("OAG", "Auditor General's Open Recommendations", buckets.filterOag(deduped), true),
                    buckets.section("INTERNAL", "Internal Audit Open Recommendations", buckets.filterInternal(deduped), true),
                    buckets.section("QMS", "QMS Open Audit Recommendations", buckets.filterQms(deduped), true),
                    buckets.section("CONSOLIDATED", "Consolidated Open Audit Recommendations", deduped, true)));
        } else if (qmsLeader) {
            List<AuditRecommendationProjection> qms = buckets.filterQms(deduped);
            response.setSections(List.of(
                    buckets.section("QMS", "QMS Open Audit Recommendations", qms, true),
                    buckets.section("CONSOLIDATED", "Consolidated QMS Open Recommendations", qms, true)));
        } else {
            response.setSections(List.of(
                    buckets.section("OAG", "Auditor General's Open Recommendations", buckets.filterOag(deduped), false),
                    buckets.section("INTERNAL", "Internal Audit Open Recommendations", buckets.filterInternal(deduped), false),
                    buckets.section("QMS", "QMS Open Audit Recommendations", buckets.filterQms(deduped), false),
                    buckets.section("CONSOLIDATED", "Consolidated Open Audit Recommendations", deduped, false)));
        }
        return response;
    }

    SummaryMatrixPeriod validatePeriod(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid reporting period: dateFrom must be on or before dateTo");
        }
        String label;
        if (from != null && to != null) label = from + " to " + to;
        else if (from != null) label = "From " + from;
        else if (to != null) label = "Until " + to;
        else label = "All periods";
        return new SummaryMatrixPeriod(from, to, label);
    }
}
