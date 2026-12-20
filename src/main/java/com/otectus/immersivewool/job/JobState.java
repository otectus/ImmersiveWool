package com.otectus.immersivewool.job;

import java.util.Locale;

/** The job state machine (spec 12). IDLE is represented by the absence of a job. */
public enum JobState {
    /** Active recipe reserved, scored work not started: Start, or exact cancellation. */
    COUNT_IN,
    /** Active simulation or passive operation in progress: seal/pause, complete, or hold. */
    RUNNING,
    /** Saved active work with no controller: resume the same work and seed. */
    SEALED,
    /** Result committed and waiting for output space: take output once. */
    READY,
    /** Missing recipe support, item or schema: kept byte-for-byte until support returns. */
    HELD;

    public String translationKey() {
        return "job_state.immersive_wool." + name().toLowerCase(Locale.ROOT);
    }
}
