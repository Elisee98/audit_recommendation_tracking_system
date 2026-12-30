package com.rra.ops.process;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.rra.ops.exception.BusinessRuleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Default {@link BackupCommandRunner} backed by {@link ProcessBuilder}.
 *
 * <p>Matches the monolith behavior: stderr is merged into stdout, the process has
 * a 60-minute timeout, and a killed process is reported as timed out.
 */
@Component
public class ProcessBackupCommandRunner implements BackupCommandRunner {

    private static final Logger log = LoggerFactory.getLogger(ProcessBackupCommandRunner.class);

    private static final long TIMEOUT_MINUTES = 60;

    @Override
    public BackupCommandResult execute(List<String> command, Map<String, String> environment) {
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(command);
            if (environment != null && !environment.isEmpty()) {
                processBuilder.environment().putAll(environment);
            }
            processBuilder.redirectErrorStream(true);

            log.info("Running command: {}", String.join(" ", command));
            Process process = processBuilder.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("process: {}", line);
                    output.append(line).append('\n');
                }
            }

            boolean finished = process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                log.warn("Process killed after {} minutes: {}", TIMEOUT_MINUTES, command.get(0));
                return new BackupCommandResult(-1, output.toString().trim(), true);
            }

            String trimmed = output.toString().trim();
            int exitCode = process.exitValue();
            log.debug("Process '{}' exited with code {}", command.get(0), exitCode);
            return new BackupCommandResult(exitCode, trimmed, false);
        } catch (IOException e) {
            throw new BusinessRuleException("Could not start process: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessRuleException("Process was interrupted", e);
        }
    }
}