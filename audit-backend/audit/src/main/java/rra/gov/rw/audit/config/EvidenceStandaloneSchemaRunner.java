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
 * Hibernate {@code ddl-auto=update} does not reliably drop NOT NULL on existing PostgreSQL columns.
 * Standalone department evidence requires NULL {@code audit_recommendation_id} (and nullable file columns).
 * This runs once at startup; ALTER ... DROP NOT NULL is safe to repeat when already nullable.
 *
 * <p><b>Disabled on the {@code test-server} profile</b> because Flyway V001 creates the evidence
 * table with the correct nullable columns.  This runner is retained only for backward compatibility
 * with databases that were created before V001 existed.
 */
@Component
@Order(Integer.MAX_VALUE)
@Profile("!test-server")
@Slf4j
public class EvidenceStandaloneSchemaRunner implements ApplicationRunner {

    private final DataSource dataSource;

    public EvidenceStandaloneSchemaRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("ALTER TABLE evidence ALTER COLUMN audit_recommendation_id DROP NOT NULL");
            st.execute("ALTER TABLE evidence ALTER COLUMN file_name DROP NOT NULL");
            st.execute("ALTER TABLE evidence ALTER COLUMN file_path DROP NOT NULL");
            log.info("Evidence table: audit_recommendation_id, file_name, file_path allow NULL (standalone evidence).");
        } catch (SQLException e) {
            log.warn("Could not relax evidence NOT NULL constraints (ok if already nullable): {}", e.getMessage());
        }
    }
}
