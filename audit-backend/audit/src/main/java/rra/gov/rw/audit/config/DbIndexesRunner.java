package rra.gov.rw.audit.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Decoupled infrastructure runner: adds missing indexes for the hot query paths
 * (FK lookups, status filters, recipient lookups). Hibernate {@code ddl-auto=update}
 * does not create indexes on plain FK columns, so these queries would otherwise do
 * sequential scans as the tables grow. Every statement is idempotent.
 *
 * <p><b>Disabled on the {@code test-server} profile</b> because Flyway V001 creates all
 * required indexes.  This runner is retained only for backward compatibility with
 * databases that were created before V001 existed.
 */
@Component
@Order(Integer.MAX_VALUE)
@Profile("!test-server")
@Slf4j
public class DbIndexesRunner implements ApplicationRunner {

    private static final String[] INDEX_DDL = {
            // audit_recommendations — workflow/dashboard filters
            "CREATE INDEX IF NOT EXISTS idx_recs_status ON audit_recommendations (status)",
            "CREATE INDEX IF NOT EXISTS idx_recs_workflow_status ON audit_recommendations (workflow_status)",
            "CREATE INDEX IF NOT EXISTS idx_recs_responsible_dept ON audit_recommendations (responsible_department_id)",
            "CREATE INDEX IF NOT EXISTS idx_recs_uploaded_by ON audit_recommendations (uploaded_by_user_id)",
            "CREATE INDEX IF NOT EXISTS idx_recs_is_deleted ON audit_recommendations (is_deleted)",
            // evidence — per-recommendation / per-user lookups
            "CREATE INDEX IF NOT EXISTS idx_evidence_recommendation ON evidence (audit_recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_evidence_uploaded_by ON evidence (uploaded_by)",
            "CREATE INDEX IF NOT EXISTS idx_evidence_is_deleted ON evidence (is_deleted)",
            // department_responses — per-recommendation + per-owner
            "CREATE INDEX IF NOT EXISTS idx_dept_responses_recommendation ON department_responses (recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_dept_responses_submitted_by ON department_responses (submitted_by_user_id)",
            "CREATE INDEX IF NOT EXISTS idx_dept_responses_status ON department_responses (status)",
            // comments / reminders / notifications / meeting_requests
            "CREATE INDEX IF NOT EXISTS idx_comments_recommendation ON comments (audit_recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_reminders_recommendation ON reminders (audit_recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_reminders_recipient ON reminders (recipient_email)",
            "CREATE INDEX IF NOT EXISTS idx_notifications_recipient ON notifications (recipient_email)",
            "CREATE INDEX IF NOT EXISTS idx_notifications_is_read ON notifications (is_read)",
            "CREATE INDEX IF NOT EXISTS idx_notifications_recommendation ON notifications (recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_meeting_requests_recommendation ON meeting_requests (audit_recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_meeting_requests_recipient ON meeting_requests (recipient_email)",
            "CREATE INDEX IF NOT EXISTS idx_meeting_requests_requested_by ON meeting_requests (requested_by)",
            "CREATE INDEX IF NOT EXISTS idx_meeting_requests_status ON meeting_requests (status)",
            // collection table + user lookups
            "CREATE INDEX IF NOT EXISTS idx_rec_activities_recommendation ON recommendation_activities (recommendation_id)",
            "CREATE INDEX IF NOT EXISTS idx_users_role ON users (role)",
            "CREATE INDEX IF NOT EXISTS idx_users_is_deleted ON users (is_deleted)",
    };

    private final DataSource dataSource;

    public DbIndexesRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection conn = dataSource.getConnection()) {
            if (!isPostgres(conn)) {
                log.info("Non-PostgreSQL datasource detected; skipping performance indexes.");
                return;
            }
            try (Statement st = conn.createStatement()) {
                int applied = 0;
                for (String ddl : INDEX_DDL) {
                    try {
                        st.execute(ddl);
                        applied++;
                    } catch (SQLException e) {
                        log.warn("Index not applied ({}): {}", ddl, e.getMessage());
                    }
                }
                log.info("Applied {} performance indexes.", applied);
            }
        } catch (SQLException e) {
            log.warn("Could not apply performance indexes: {}", e.getMessage());
        }
    }

    private boolean isPostgres(Connection conn) {
        try {
            return conn.getMetaData().getDatabaseProductName().toLowerCase().contains("postgresql");
        } catch (SQLException e) {
            return false;
        }
    }
}
