package com.otectus.immersivewool.minigame;

/**
 * Pure-Java deterministic hands-on carding and momentum spinning simulation.
 * Zero Minecraft dependencies; quality integrates strictly over wound fiber length
 * so outcomes are independent of FPS, mouse sensitivity, or packet timing.
 */
public final class HandsOnSpinning {
    public static final int STATE_MAGIC = -201;

    public static final int STAGE_CARDING = 0;
    public static final int STAGE_ROLAG_READY = 1;
    public static final int STAGE_CATCH_LEADER = 2;
    public static final int STAGE_SPINNING = 3;
    public static final int STAGE_DONE = 4;

    public static final int CLUMP_COUNT = 12;
    public static final int CARD_ALIGN_TARGET = 800;

    private int stage = STAGE_CARDING;
    private final int[] clumps = new int[CLUMP_COUNT];
    private boolean cardersHeld = true;

    private int wheelSpeed;         // 0..1200 milli-units
    private int wheelAngle;         // 0..3599 tenth-degrees
    private int distaffRemaining;   // 0..targetWound
    private int bobbinWound;        // 0..targetWound
    private int targetWound = 9000;
    private int currentDrawMilli = 420; // 0..1000
    private int slackBow;           // 0..1000
    private int strain;             // 0..1000
    private int twistPoint;         // 0..999 traveling indicator along strand
    private boolean slippedEnd;
    private int units = 1;

    private long qualityNumerator;
    private long qualityDenominator;

    public HandsOnSpinning(int units) {
        this.units = Math.max(1, units);
        this.targetWound = targetWoundFor(this.units);
        this.distaffRemaining = this.targetWound;
    }

    public static int targetWoundFor(int units) {
        return 7600 + Math.min(8, Math.max(1, units)) * 550;
    }

    public void applyCardStroke(float lx, float lz, float vx, float vz) {
        if (stage != STAGE_CARDING) return;
        double speed = Math.hypot(vx, vz);
        if (speed < 0.015) speed = 0.045;
        double baseGain = Math.min(360.0, 120.0 + speed * 420.0);

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 4; c++) {
                double cx = (4.6 + c * 2.15) / 16.0;
                double cz = (4.8 + r * 2.35) / 16.0;
                double dist = Math.hypot(lx - cx, lz - cz);
                if (dist <= 0.28) {
                    double weight = 1.0 - (dist / 0.28) * 0.55;
                    int idx = r * 4 + c;
                    clumps[idx] = Math.min(1000, clumps[idx] + (int) Math.round(baseGain * weight));
                }
            }
        }
        if (averageCardAlignment() >= CARD_ALIGN_TARGET) {
            stage = STAGE_ROLAG_READY;
        }
    }

    public boolean rollRolag() {
        if (stage != STAGE_ROLAG_READY && averageCardAlignment() < CARD_ALIGN_TARGET) {
            return false;
        }
        for (int i = 0; i < CLUMP_COUNT; i++) clumps[i] = 1000;
        stage = STAGE_CATCH_LEADER;
        targetWound = targetWoundFor(units);
        distaffRemaining = targetWound;
        bobbinWound = 0;
        slackBow = 0;
        strain = 0;
        slippedEnd = false;
        return true;
    }

    public boolean catchLeader() {
        if (stage != STAGE_CATCH_LEADER) return false;
        stage = STAGE_SPINNING;
        slippedEnd = false;
        currentDrawMilli = 420;
        wheelSpeed = Math.max(wheelSpeed, 380);
        return true;
    }

    public boolean rejoinEnd() {
        if (stage != STAGE_SPINNING || !slippedEnd) return false;
        slippedEnd = false;
        strain = Math.min(strain, 260);
        slackBow = Math.min(slackBow, 150);
        currentDrawMilli = 420;
        return true;
    }

    public void pushRim(int impulse) {
        if (stage < STAGE_CATCH_LEADER || stage >= STAGE_DONE) return;
        int add = Math.max(160, Math.min(520, impulse));
        wheelSpeed = Math.min(1150, Math.max(460, wheelSpeed + add));
    }

    public void setCardersHeld(boolean held) {
        this.cardersHeld = held;
    }

    public void step(int dtTicks, float targetDrawNorm, boolean holdingHand, float assistScale) {
        int ticks = Math.max(1, Math.min(20, dtTicks));
        int requestedDraw = Math.max(0, Math.min(1000, Math.round(targetDrawNorm * 1000f)));
        float assist = Math.max(1.0f, Math.min(2.0f, assistScale));

        for (int t = 0; t < ticks; t++) {
            if (stage >= STAGE_DONE) {
                wheelSpeed = 0;
                break;
            }
            if (wheelSpeed > 0) {
                wheelAngle = (wheelAngle + Math.max(1, wheelSpeed / 6)) % 3600;
                int drag = holdingHand && stage == STAGE_SPINNING && !slippedEnd ? 5 : 8;
                wheelSpeed = Math.max(0, wheelSpeed - drag);
            }

            if (stage != STAGE_SPINNING) {
                continue;
            }

            int prevDraw = currentDrawMilli;
            int stepCap = 70;
            int rawDelta = requestedDraw - prevDraw;
            int moveDelta = Math.max(-stepCap, Math.min(stepCap, rawDelta));
            currentDrawMilli = Math.max(0, Math.min(1000, prevDraw + moveDelta));

            if (!holdingHand) {
                // Releasing hand lets the wheel coast safely to rest with no strain/slack penalty
                strain = Math.max(0, strain - 14);
                slackBow = Math.max(0, slackBow - 10);
                continue;
            }

            if (slippedEnd || wheelSpeed < 90) {
                continue;
            }

            // Detect excess inward feed vs overdrawing
            int halfBand = (int) Math.round(240 * assist);
            int lowBound = Math.max(120, 480 - halfBand);
            int highBound = Math.min(900, 520 + halfBand);

            if (currentDrawMilli < lowBound || moveDelta < -42) {
                int excess = (currentDrawMilli < lowBound ? 28 : 0) + (moveDelta < -42 ? 32 : 0);
                slackBow = Math.min(1000, slackBow + excess);
                strain = Math.max(0, strain - 22);
            } else if (currentDrawMilli > highBound || moveDelta > 45) {
                int over = (currentDrawMilli > highBound ? 32 : 0) + (moveDelta > 45 ? 36 : 0);
                strain = Math.min(1000, strain + over);
                slackBow = Math.max(0, slackBow - 24);
                if (strain >= 1000) {
                    slippedEnd = true;
                    wheelSpeed = Math.min(wheelSpeed, 220);
                    continue;
                }
            } else {
                // Steady drafting band: wheel takes up slack and relaxes strain smoothly
                slackBow = Math.max(0, slackBow - 28);
                strain = Math.max(0, strain - 24);
            }

            twistPoint = (twistPoint + Math.max(15, wheelSpeed / 12)) % 1000;

            if (slackBow < 680) {
                int uptake = Math.max(24, wheelSpeed / 8);
                int actual = Math.min(uptake, Math.max(1, distaffRemaining));
                distaffRemaining = Math.max(0, distaffRemaining - actual);
                bobbinWound = Math.min(targetWound, bobbinWound + actual);

                int segQuality = segmentQuality();
                qualityNumerator += (long) actual * segQuality;
                qualityDenominator += actual;

                if (bobbinWound >= targetWound) {
                    stage = STAGE_DONE;
                    wheelSpeed = 0;
                    slackBow = 0;
                    strain = 0;
                    break;
                }
            }
        }
    }

    private int segmentQuality() {
        int q = SimMath.ONE;
        if (slackBow > 160) {
            q -= (int) ((slackBow - 160) * 5.2);
        }
        if (strain > 220) {
            q -= (int) ((strain - 220) * 5.5);
        }
        if (wheelSpeed < 240) {
            q -= (240 - wheelSpeed) * 6;
        }
        return Math.max(2200, Math.min(SimMath.ONE, q));
    }

    public int averageCardAlignment() {
        int sum = 0;
        for (int v : clumps) sum += v;
        return sum / CLUMP_COUNT;
    }

    public boolean isDone() {
        return stage == STAGE_DONE;
    }

    public int finalScore() {
        if (qualityDenominator <= 0) return 6500;
        int avg = (int) (qualityNumerator / qualityDenominator);
        return Math.max(2000, Math.min(SimMath.ONE, avg));
    }

    public int stage() {
        return stage;
    }

    public int clump(int index) {
        return clumps[Math.max(0, Math.min(CLUMP_COUNT - 1, index))];
    }

    public boolean cardersHeld() {
        return cardersHeld;
    }

    public int wheelSpeed() {
        return wheelSpeed;
    }

    public int wheelAngleTenthDeg() {
        return wheelAngle;
    }

    public float bobbinFillRatio() {
        return targetWound <= 0 ? 0f : Math.max(0f, Math.min(1f, bobbinWound / (float) targetWound));
    }

    public float distaffFillRatio() {
        return targetWound <= 0 ? 0f : Math.max(0f, Math.min(1f, distaffRemaining / (float) targetWound));
    }

    public float drawNorm() {
        return currentDrawMilli / 1000f;
    }

    public int slackBow() {
        return slackBow;
    }

    public int strain() {
        return strain;
    }

    public int twistPoint() {
        return twistPoint;
    }

    public boolean slippedEnd() {
        return slippedEnd;
    }

    public int[] saveState() {
        int[] out = new int[26];
        out[0] = STATE_MAGIC;
        out[1] = stage;
        for (int i = 0; i < CLUMP_COUNT; i++) out[2 + i] = clumps[i];
        out[14] = wheelSpeed;
        out[15] = wheelAngle;
        out[16] = distaffRemaining;
        out[17] = bobbinWound;
        out[18] = targetWound;
        out[19] = currentDrawMilli;
        out[20] = slackBow;
        out[21] = strain;
        out[22] = (slippedEnd ? 1 : 0) | (cardersHeld ? 2 : 0);
        out[23] = (int) Math.min(Integer.MAX_VALUE, qualityDenominator);
        out[24] = qualityDenominator > 0 ? (int) (qualityNumerator / qualityDenominator) : SimMath.ONE;
        out[25] = units;
        return out;
    }

    public static HandsOnSpinning loadState(int[] raw, int fallbackUnits) {
        if (raw != null && raw.length >= 26 && raw[0] == STATE_MAGIC) {
            int units = Math.max(1, raw[25]);
            HandsOnSpinning sim = new HandsOnSpinning(units);
            sim.stage = Math.max(STAGE_CARDING, Math.min(STAGE_DONE, raw[1]));
            for (int i = 0; i < CLUMP_COUNT; i++) {
                sim.clumps[i] = Math.max(0, Math.min(1000, raw[2 + i]));
            }
            sim.wheelSpeed = Math.max(0, Math.min(1200, raw[14]));
            sim.wheelAngle = Math.max(0, raw[15]) % 3600;
            sim.targetWound = Math.max(1000, raw[18]);
            sim.distaffRemaining = Math.max(0, Math.min(sim.targetWound, raw[16]));
            sim.bobbinWound = Math.max(0, Math.min(sim.targetWound, raw[17]));
            sim.currentDrawMilli = Math.max(0, Math.min(1000, raw[19]));
            sim.slackBow = Math.max(0, Math.min(1000, raw[20]));
            sim.strain = Math.max(0, Math.min(1000, raw[21]));
            sim.slippedEnd = (raw[22] & 1) != 0;
            sim.cardersHeld = (raw[22] & 2) != 0;
            long qDen = Math.max(0, raw[23]);
            int avgQ = Math.max(2000, Math.min(SimMath.ONE, raw[24]));
            sim.qualityDenominator = qDen;
            sim.qualityNumerator = qDen * avgQ;
            return sim;
        }
        // Migrate legacy v1 SpinningSimulation state gracefully
        HandsOnSpinning migrated = new HandsOnSpinning(fallbackUnits);
        if (raw != null && raw.length >= 4) {
            int oldStage = raw[0];
            int oldSubProgress = Math.max(0, Math.min(10_000, raw[1]));
            if (oldStage <= 0) {
                int fill = Math.min(790, (oldSubProgress * 790) / 10_000);
                for (int i = 0; i < CLUMP_COUNT; i++) migrated.clumps[i] = fill;
                migrated.stage = STAGE_CARDING;
            } else {
                for (int i = 0; i < CLUMP_COUNT; i++) migrated.clumps[i] = 1000;
                migrated.stage = STAGE_SPINNING;
                migrated.bobbinWound = (int) ((oldSubProgress / 10_000.0) * migrated.targetWound * 0.9);
                migrated.distaffRemaining = Math.max(100, migrated.targetWound - migrated.bobbinWound);
                migrated.qualityDenominator = migrated.bobbinWound;
                migrated.qualityNumerator = (long) migrated.bobbinWound * 8000L;
            }
        }
        return migrated;
    }
}
