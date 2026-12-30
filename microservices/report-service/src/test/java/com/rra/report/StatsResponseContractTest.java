package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.rra.report.dto.StatsResponse;
import org.junit.jupiter.api.Test;

class StatsResponseContractTest {

    @Test
    void exposesMonolithDashboardTotalName() {
        StatsResponse response = new StatsResponse();
        response.setTotal(12);
        response.setUploaded(8);
        response.setSubmitted(5);
        response.setValidated(3);

        assertEquals(12, response.getTotalRecommendations());
        assertEquals(8, response.getUploaded());
        assertEquals(5, response.getSubmitted());
        assertEquals(3, response.getValidated());
    }

    @Test
    void pendingCompletedArePopulatedNotStuckAtZero() {
        StatsResponse response = new StatsResponse();
        response.setPending(7);
        response.setCompleted(5);

        assertEquals(7, response.getPending());
        assertEquals(5, response.getCompleted());
    }
}
