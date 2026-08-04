package auca.ac.rw.audit.dto;

import java.util.List;

/**
 * API response for a multi-file upload. Reports which files were stored successfully
 * and which were rejected (with the reason), so the caller can surface partial results.
 * Plain Java (no Lombok) to match EvidenceResponse.
 */
public final class BulkEvidenceUploadResponse {

    private final List<EvidenceResponse> uploaded;
    private final List<String> rejected;

    public BulkEvidenceUploadResponse(List<EvidenceResponse> uploaded, List<String> rejected) {
        this.uploaded = uploaded;
        this.rejected = rejected;
    }

    public List<EvidenceResponse> getUploaded() {
        return uploaded;
    }

    public List<String> getRejected() {
        return rejected;
    }
}
