package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.rra.report.dto.SummaryMatrixPeriod;
import com.rra.report.dto.SummaryMatrixResponse;
import com.rra.report.dto.SummaryMatrixRow;
import com.rra.report.dto.SummaryMatrixSection;
import com.rra.report.service.SummaryMatrixExporter;
import org.junit.jupiter.api.Test;

/**
 * Writes a sample workbook to target/ for manual open-check in Excel:
 * sections, headers, numeric cells, ARTS status fills, period in title.
 */
class SummaryMatrixSampleFileTest {

    @Test
    void writesSampleWorkbookForManualInspection() throws Exception {
        SummaryMatrixResponse resp = new SummaryMatrixResponse();
        resp.setPeriod(new SummaryMatrixPeriod(
                java.time.LocalDate.of(2025, 7, 1), java.time.LocalDate.of(2026, 6, 30),
                "2025-07-01 to 2026-06-30"));
        resp.setScope("ORGANIZATION");

        SummaryMatrixSection oag = new SummaryMatrixSection("OAG", "Auditor General's Open Recommendations");
        SummaryMatrixRow oagRow = new SummaryMatrixRow("Finance Department (FIND)");
        oagRow.setTnr(2); oagRow.setFi(1); oagRow.setPi(1); oagRow.finish();
        oag.setRows(List.of(oagRow));
        oag.setTotal(SummaryMatrixRow.total("Total", List.of(oagRow)));

        SummaryMatrixSection internal = new SummaryMatrixSection("INTERNAL", "Internal Audit Open Recommendations");
        SummaryMatrixRow a = new SummaryMatrixRow("Customs Services Department (CSD)");
        a.setTnr(4); a.setFi(1); a.setPi(1); a.setNi(1); a.setNotApplicable(1); a.finish();
        SummaryMatrixRow b = new SummaryMatrixRow("Domestic Taxes Department (DTD)");
        b.setTnr(0); b.finish(); // zero denominator -> 0%
        internal.setRows(List.of(a, b));
        internal.setTotal(SummaryMatrixRow.total("Total", List.of(a, b)));

        SummaryMatrixSection qms = new SummaryMatrixSection("QMS", "QMS Open Audit Recommendations");
        SummaryMatrixRow q = new SummaryMatrixRow("Information Technology & Digital Transformation Department (ITDTD)");
        q.setTnr(3); q.setPi(1); q.setNi(1); q.setBeyondControl(1); q.finish();
        qms.setRows(List.of(q));
        qms.setTotal(SummaryMatrixRow.total("Total", List.of(q)));

        SummaryMatrixSection cons = new SummaryMatrixSection("CONSOLIDATED", "Consolidated Open Audit Recommendations");
        cons.setRows(List.of(a, b, q, oagRow));
        cons.setTotal(SummaryMatrixRow.total("Total", List.of(a, b, q, oagRow)));

        resp.setSections(List.of(oag, internal, qms, cons));

        byte[] bytes = new SummaryMatrixExporter().toXlsx(resp);
        Path out = Path.of("target", "sample-summary-matrix.xlsx");
        Files.createDirectories(out.getParent());
        Files.write(out, bytes);
        assertTrue(Files.size(out) > 0);
        assertTrue(Files.exists(out));
    }
}
