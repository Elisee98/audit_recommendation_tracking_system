package com.rra.ops.process;

/** Outcome of an external command execution. */
public record BackupCommandResult(int exitCode, String output, boolean timedOut) {

    /** True when the process finished with exit code 0 within the timeout. */
    public boolean succeeded() {
        return !timedOut && exitCode == 0;
    }
}