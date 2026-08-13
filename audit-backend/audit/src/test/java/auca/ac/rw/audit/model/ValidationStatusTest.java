package auca.ac.rw.audit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ValidationStatusTest {

    @Test
    void notImplementedIsSupportedAsFinalDirectorVerdict() {
        assertEquals(
                AuditRecommendation.ValidationStatus.NOT_IMPLEMENTED,
                AuditRecommendation.ValidationStatus.valueOf("NOT_IMPLEMENTED")
        );
    }
}
