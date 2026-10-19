package com.rra.report.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.SummaryMatrixPeriod;
import com.rra.report.dto.SummaryMatrixRow;
import com.rra.report.dto.SummaryMatrixSection;
import org.springframework.security.access.AccessDeniedException;

/** Period/type/unit filtering, bucketing and section building for the matrix. */
class SummaryMatrixBuckets {

    enum Bucket { FI, PI, NI, NA, BEYOND }

    record TrustedUnit(String department, String unit) {}

    List<AuditRecommendationProjection> filterByPeriod(List<AuditRecommendationProjection> source,
                                                      SummaryMatrixPeriod period) {
        if (period.getDateFrom() == null && period.getDateTo() == null) return List.copyOf(source);
        List<AuditRecommendationProjection> out = new ArrayList<>();
        for (AuditRecommendationProjection r : source) {
            java.time.LocalDate d = SummaryMatrixPeriod.recordDate(r);
            if (d == null) continue;
            if (period.getDateFrom() != null && d.isBefore(period.getDateFrom())) continue;
            if (period.getDateTo() != null && d.isAfter(period.getDateTo())) continue;
            out.add(r);
        }
        return out;
    }

    TrustedUnit resolveTrustedUnit(Map<String, Object> raw, String jwtDepartment) {
        String department = raw != null && raw.get("department") != null
                ? String.valueOf(raw.get("department")) : jwtDepartment;
        String unit = raw != null && raw.get("subUnit") != null
                ? String.valueOf(raw.get("subUnit")) : null;
        if (unit == null || unit.isBlank()) {
            throw new AccessDeniedException("Unit scope could not be resolved for this account");
        }
        return new TrustedUnit(department, unit.trim());
    }

    List<AuditRecommendationProjection> filterUnit(List<AuditRecommendationProjection> source, TrustedUnit unit) {
        List<AuditRecommendationProjection> out = new ArrayList<>();
        for (AuditRecommendationProjection r : source) {
            if (unit.department() != null && !unit.department().isBlank()
                    && r.getResponsibleDepartment() != null && !r.getResponsibleDepartment().isBlank()
                    && !r.getResponsibleDepartment().trim().equalsIgnoreCase(unit.department().trim())) {
                continue;
            }
            if (!unitMatches(unit.unit(), effectiveUnit(r))) continue;
            out.add(r);
        }
        return out;
    }

    static boolean unitMatches(String directorUnit, String recordUnit) {
        if (directorUnit == null || directorUnit.isBlank()) return true;
        if (recordUnit == null || recordUnit.isBlank()) return true;
        String d = directorUnit.trim();
        String rec = recordUnit.trim();
        return rec.equalsIgnoreCase(d) || rec.toLowerCase().startsWith((d + " - ").toLowerCase());
    }

    static String effectiveUnit(AuditRecommendationProjection r) {
        if (r.getTargetUnit() != null && !r.getTargetUnit().isBlank()) return r.getTargetUnit().trim();
        if (r.getResponsibleUnit() != null && !r.getResponsibleUnit().isBlank()) return r.getResponsibleUnit().trim();
        return null;
    }

    static String normalizedType(AuditRecommendationProjection r) {
        if (r.getRecommendationType() == null) return "";
        return r.getRecommendationType().trim().toUpperCase().replace("/", "_").replace("-", "_");
    }

    static boolean isOag(AuditRecommendationProjection r) { return "OAG".equals(normalizedType(r)); }

    static boolean isInternal(AuditRecommendationProjection r) {
        String t = normalizedType(r);
        return "IA".equals(t) || "EA".equals(t);
    }

    static boolean isQms(AuditRecommendationProjection r) {
        String t = normalizedType(r);
        return "QMS_IA".equals(t) || "QMS_EA".equals(t);
    }

    List<AuditRecommendationProjection> filterOag(List<AuditRecommendationProjection> s) {
        return s.stream().filter(SummaryMatrixBuckets::isOag).toList();
    }

    List<AuditRecommendationProjection> filterInternal(List<AuditRecommendationProjection> s) {
        return s.stream().filter(SummaryMatrixBuckets::isInternal).toList();
    }

    List<AuditRecommendationProjection> filterQms(List<AuditRecommendationProjection> s) {
        return s.stream().filter(SummaryMatrixBuckets::isQms).toList();
    }

    List<AuditRecommendationProjection> dedupe(List<AuditRecommendationProjection> source) {
        Set<Long> seen = new LinkedHashSet<>();
        List<AuditRecommendationProjection> out = new ArrayList<>();
        List<AuditRecommendationProjection> noId = new ArrayList<>();
        for (AuditRecommendationProjection r : source) {
            if (r.getId() == null) { noId.add(r); continue; }
            if (seen.add(r.getId())) out.add(r);
        }
        out.addAll(noId);
        return out;
    }

    static Bucket bucketOf(AuditRecommendationProjection r) {
        String v = ((r.getImplementationStatus() == null ? "" : r.getImplementationStatus()) + " "
                + (r.getWorkflowStatus() == null ? "" : r.getWorkflowStatus())).toUpperCase();
        if (v.contains("NOT_APPLICABLE") || v.contains("NOTAPPLICABLE")) return Bucket.NA;
        if (v.contains("BEYOND")) return Bucket.BEYOND;
        if (v.contains("FULLY_IMPLEMENTED") || v.contains("VALIDATED")) return Bucket.FI;
        if (v.contains("NOT_IMPLEMENTED") || v.contains("NOTIMPLEMENTED")) return Bucket.NI;
        if (v.contains("IN_PROGRESS") || v.contains("INPROGRESS") || v.contains("PARTIALLY")) return Bucket.PI;
        return Bucket.NI;
    }

    SummaryMatrixSection section(String key, String title,
                                        List<AuditRecommendationProjection> records, boolean byDepartment) {
        SummaryMatrixSection section = new SummaryMatrixSection(key, title);
        if (!byDepartment) {
            String label = records.isEmpty() ? "Unit" : orUnit(records.get(0));
            SummaryMatrixRow single = new SummaryMatrixRow(label);
            for (AuditRecommendationProjection r : records) addToRow(single, r);
            single.finish();
            section.setRows(List.of(single));
            section.setTotal(SummaryMatrixRow.total("Total", List.of(single)));
            return section;
        }
        Map<String, SummaryMatrixRow> rows = new LinkedHashMap<>();
        for (AuditRecommendationProjection r : records) {
            String dept = r.getResponsibleDepartment() == null || r.getResponsibleDepartment().isBlank()
                    ? "Unassigned" : r.getResponsibleDepartment().trim();
            SummaryMatrixRow row = rows.computeIfAbsent(dept, SummaryMatrixRow::new);
            addToRow(row, r);
        }
        List<SummaryMatrixRow> list = new ArrayList<>(rows.values());
        list.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getLabel(), b.getLabel()));
        for (SummaryMatrixRow row : list) row.finish();
        section.setRows(list);
        section.setTotal(SummaryMatrixRow.total("Total", list));
        return section;
    }

    private void addToRow(SummaryMatrixRow row, AuditRecommendationProjection r) {
        row.setTnr(row.getTnr() + 1);
        switch (bucketOf(r)) {
            case FI -> row.setFi(row.getFi() + 1);
            case PI -> row.setPi(row.getPi() + 1);
            case NI -> row.setNi(row.getNi() + 1);
            case NA -> row.setNotApplicable(row.getNotApplicable() + 1);
            case BEYOND -> row.setBeyondControl(row.getBeyondControl() + 1);
        }
    }

    private String orUnit(AuditRecommendationProjection r) {
        String u = effectiveUnit(r);
        return u == null || u.isBlank() ? "Unit" : u;
    }
}
