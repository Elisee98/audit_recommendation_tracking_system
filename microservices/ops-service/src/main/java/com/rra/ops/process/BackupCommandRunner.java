package com.rra.ops.process;

import java.util.List;
import java.util.Map;

/**
 * Runs external PostgreSQL commands (pg_dump / psql) for backup and restore.
 *
 * <p>Defined as an interface so {@link com.rra.ops.service.BackupService} can be
 * tested without spawning real processes. Repeatable across services that need
 * external process execution.
 */
public interface BackupCommandRunner {

    /**
     * Execute an external command and await its completion.
     *
     * @param command     executable and arguments (never null)
     * @param environment extra environment variables passed to the process
     * @return the process outcome; never null
     * @throws com.rra.ops.exception.BusinessRuleException if the process cannot be started
     */
    BackupCommandResult execute(List<String> command, Map<String, String> environment);
}