package com.otectus.immersivewool.client.animation;

/**
 * Small, render-thread-only animation primitives. They deliberately consume synchronized values rather than a free
 * running world clock: a rotor coasts only briefly after its last changing sample, while a follower removes packet
 * steps without predicting unbounded work that the server has not performed.
 */
public final class MechanicalAnimationState {
    public static final class Rotor {
        private static final double STALE_AFTER_TICKS = 14.0;
        private double lastTime = Double.NaN;
        private double lastMovingSampleTime = Double.NEGATIVE_INFINITY;
        private long sample;
        private double angle;
        private double speed;
        private boolean initialized;
        private boolean wasRequested;

        /**
         * Advances a rotor in degrees. {@code sample} must advance with authoritative work. Passive work can set
         * {@code continuous} because it has no player pause state; active work stops after a short stale-sample grace.
         */
        public double update(double time, long sample, boolean requested, boolean continuous,
                             double nominalSpeed, boolean reducedMotion) {
            if (!initialized || time < lastTime) {
                initialized = true;
                this.sample = sample;
                lastTime = time;
                lastMovingSampleTime = requested ? time : Double.NEGATIVE_INFINITY;
            }
            if (sample != this.sample) {
                this.sample = sample;
                lastMovingSampleTime = time;
            } else if (requested && !wasRequested) {
                lastMovingSampleTime = time;
            }

            double dt = Math.max(0.0, Math.min(4.0, time - lastTime));
            lastTime = time;
            wasRequested = requested;
            if (reducedMotion) {
                speed = 0.0;
                angle = 0.0;
                return angle;
            }

            boolean fresh = continuous || time - lastMovingSampleTime <= STALE_AFTER_TICKS;
            double target = requested && fresh ? Math.max(0.0, nominalSpeed) : 0.0;
            double acceleration = target > speed ? 2.4 : 1.35;
            speed = approach(speed, target, acceleration * dt);
            angle = wrapDegrees(angle + speed * dt);
            return angle;
        }

        public double speed() {
            return speed;
        }
    }

    /** A rate-bounded scalar follower for progress, shuttle and beater values received in coarse snapshots. */
    public static final class Follower {
        private double lastTime = Double.NaN;
        private double value;

        public double update(double time, double target, double unitsPerTick) {
            if (Double.isNaN(lastTime) || time < lastTime) {
                lastTime = time;
                value = target;
                return value;
            }
            double dt = Math.max(0.0, Math.min(4.0, time - lastTime));
            lastTime = time;
            value = approach(value, target, Math.max(0.0, unitsPerTick) * dt);
            return value;
        }

        public void snap(double time, double value) {
            lastTime = time;
            this.value = value;
        }
    }

    static double approach(double value, double target, double amount) {
        if (value < target) return Math.min(target, value + amount);
        return Math.max(target, value - amount);
    }

    static double wrapDegrees(double degrees) {
        double wrapped = degrees % 360.0;
        return wrapped < 0.0 ? wrapped + 360.0 : wrapped;
    }

    private MechanicalAnimationState() {
    }
}
