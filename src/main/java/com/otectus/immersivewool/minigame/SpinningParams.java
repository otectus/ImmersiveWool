package com.otectus.immersivewool.minigame;

/**
 * Timing and control values of one carding-and-spinning session, resolved from a spinning profile and snapshotted
 * into the job when it starts. Tension, band and drift values use {@link SimMath#ONE} = 1.0.
 *
 * @param countInTicks       unscored count-in before the first session (2 s)
 * @param resumeCountInTicks unscored count-in before a resumed session
 * @param cardingWork        held-Card steps that align the fibres (4 s of actual work)
 * @param spinTicks          spinning steps (12 s)
 * @param teachTicks         first spinning steps that teach and are not scored (1 s)
 * @param bandHalfWidth      half-width of the target band (0.16)
 * @param falloff            distance beyond the band over which credit falls to zero (one band-width, 0.32)
 * @param driftAmplitude     how far the band centre may drift from the middle (0.12)
 * @param driftWaypointTicks steps between drift waypoints; the centre eases between them
 * @param riseRate           tension gained per step while Feed is held
 * @param fallRate           tension lost per step while Feed is released
 */
public record SpinningParams(int countInTicks, int resumeCountInTicks, int cardingWork, int spinTicks, int teachTicks,
                             int bandHalfWidth, int falloff, int driftAmplitude, int driftWaypointTicks,
                             int riseRate, int fallRate) {
    public static final SpinningParams DEFAULT = new SpinningParams(40, 30, 80, 240, 20, 1600, 3200, 1200, 40, 200, 160);
    public static final int FIELDS = 11;

    public int[] toArray() {
        return new int[]{countInTicks, resumeCountInTicks, cardingWork, spinTicks, teachTicks, bandHalfWidth, falloff,
                driftAmplitude, driftWaypointTicks, riseRate, fallRate};
    }

    public static SpinningParams fromArray(int[] a) {
        if (a.length != FIELDS) throw new IllegalArgumentException("spinning params need " + FIELDS + " values, got " + a.length);
        SpinningParams p = new SpinningParams(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9], a[10]);
        p.validate();
        return p;
    }

    /** Rejects values that would make a session unbounded or meaningless. */
    public void validate() {
        check(countInTicks, 0, 200, "count_in_ticks");
        check(resumeCountInTicks, 0, 200, "resume_count_in_ticks");
        check(cardingWork, 1, 400, "carding_ticks");
        check(spinTicks, 20, 1200, "spinning_ticks");
        check(teachTicks, 0, spinTicks - 1, "teach_ticks");
        check(bandHalfWidth, 100, 5000, "band_half_width");
        check(falloff, 1, SimMath.ONE, "falloff");
        check(driftAmplitude, 0, 5000 - bandHalfWidth / 2, "drift_amplitude");
        check(driftWaypointTicks, 5, 400, "drift_waypoint_ticks");
        check(riseRate, 10, 2000, "rise_per_tick");
        check(fallRate, 10, 2000, "fall_per_tick");
    }

    /** Nominal duration in seconds at 20 steps per second, count-in included. */
    public int nominalSeconds() {
        return (countInTicks + cardingWork + spinTicks) / 20;
    }

    static void check(int value, int min, int max, String name) {
        if (value < min || value > max) throw new IllegalArgumentException(name + " must be in " + min + ".." + max + ", got " + value);
    }
}
