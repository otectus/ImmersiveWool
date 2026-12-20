package com.otectus.immersivewool.station;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Physical geometry and interactive targets for the Wash Tub workstation,
 * aligned directly to {@code wash_tub.json} ({@code rim Y = 8.4..9.6 px}, water {@code 2.5..8.5 px}).
 */
public final class TubGeometry {
    private TubGeometry() {}

    public static final double WATER_SURFACE_MAX_Y = 8.5 / 16.0;
    public static final double WATER_SURFACE_MIN_Y = 2.5 / 16.0;
    public static final Vec3 BUNDLE_REST_TOP = new Vec3(0.5, 8.8 / 16.0, 0.5);
    public static final Vec3 BUNDLE_SUBMERGED_BOT = new Vec3(0.5, 3.6 / 16.0, 0.5);
    public static final Vec3 DYE_CUP_CENTER = new Vec3(13.9 / 16.0, 10.2 / 16.0, 2.1 / 16.0);
    public static final Vec3 DRAIN_PERCH_CENTER = new Vec3(2.4 / 16.0, 10.0 / 16.0, 2.2 / 16.0);

    public static final AABB BASIN_HIT = StationFrame.pxBox(1.8, 2.0, 1.8, 14.2, 9.4, 14.2);
    public static final AABB BUNDLE_HIT = StationFrame.pxBox(3.4, 3.2, 3.4, 12.6, 11.4, 12.6);
    public static final AABB DYE_CUP_HIT = StationFrame.pxBox(11.6, 8.2, 0.2, 16.0, 12.8, 4.8);
    public static final AABB DRAIN_RIM_HIT = StationFrame.pxBox(0.0, 8.2, 0.2, 4.8, 12.4, 4.8);

    public static double submergeFromLocalY(double localY) {
        return Math.max(0.0, Math.min(1.0, (BUNDLE_REST_TOP.y - localY) / (BUNDLE_REST_TOP.y - BUNDLE_SUBMERGED_BOT.y)));
    }
}
