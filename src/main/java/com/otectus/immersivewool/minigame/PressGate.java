package com.otectus.immersivewool.minigame;

/**
 * Pure-Java edge/cooldown gate for focus controls and physical actions.
 *
 * <p>Prevents a single held button from repeatedly triggering edge actions while
 * supporting configurable hold/toggle accessibility modes.
 */
public final class PressGate {
    private boolean wasDown;
    private long nextAllowedTick = Long.MIN_VALUE;

    public boolean tryPress(long tick, boolean isDown, int cooldownTicks) {
        boolean triggered = false;
        if (isDown && !wasDown && tick >= nextAllowedTick) {
            triggered = true;
            nextAllowedTick = tick + Math.max(0, cooldownTicks);
        }
        wasDown = isDown;
        return triggered;
    }

    public boolean isHeld() {
        return wasDown;
    }

    public void reset() {
        wasDown = false;
        nextAllowedTick = Long.MIN_VALUE;
    }
}
