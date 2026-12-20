package com.otectus.immersivewool.client.station;

import net.minecraft.world.phys.Vec3;

/** Tracks drag stroke accumulation and smoothed velocity for physical gestures. */
public final class Gesture {
    private boolean active;
    private String zone = "";
    private Vec3 startLocal = Vec3.ZERO;
    private Vec3 lastLocal = Vec3.ZERO;
    private double lastMouseX;
    private double lastMouseY;
    private double accumulatedTravel;

    public void begin(String zone, Vec3 startLocal, double mouseX, double mouseY) {
        this.active = true;
        this.zone = zone == null ? "" : zone;
        this.startLocal = startLocal;
        this.lastLocal = startLocal;
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        this.accumulatedTravel = 0.0;
    }

    public void move(Vec3 nextLocal, double mouseX, double mouseY) {
        if (!active) return;
        accumulatedTravel += nextLocal.distanceTo(lastLocal);
        lastLocal = nextLocal;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    public void end() {
        active = false;
        zone = "";
        accumulatedTravel = 0.0;
    }

    public boolean active() {
        return active;
    }

    public String zone() {
        return zone;
    }

    public Vec3 startLocal() {
        return startLocal;
    }

    public Vec3 lastLocal() {
        return lastLocal;
    }

    public double lastMouseX() {
        return lastMouseX;
    }

    public double lastMouseY() {
        return lastMouseY;
    }

    public double accumulatedTravel() {
        return accumulatedTravel;
    }
}
