package com.otectus.immersivewool.station;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Physical geometry and interactive targets for the Weaver's Loom workstation,
 * aligned directly to {@code weavers_loom.json} ({@code Z = 6..10 px},
 * {@code post_west = [0..2]} and {@code post_east = [14..16]}).
 */
public final class LoomGeometry {
    private LoomGeometry() {}

    public static final double SHUTTLE_LEFT_X = 2.5 / 16.0;
    public static final double SHUTTLE_RIGHT_X = 13.5 / 16.0;
    public static final double SHUTTLE_Y = 8.4 / 16.0;
    public static final double SHUTTLE_Z = 7.6 / 16.0;

    public static final double BEATER_BACK_Z = 9.4 / 16.0;
    public static final double BEATER_FRONT_Z = 6.2 / 16.0;
    public static final double BEATER_Y = 6.6 / 16.0;

    public static final double HEDDLE_NEUTRAL_Y = 10.4 / 16.0;
    public static final double HEDDLE_Z = 8.4 / 16.0;
    public static final double HEDDLE_LIFT_DELTA_Y = 1.35 / 16.0;

    public static final Vec3 BOOK_REST_POS = new Vec3(1.1 / 16.0, 9.8 / 16.0, 5.2 / 16.0);
    public static final Vec3 SPOOL_PEG_MAIN = new Vec3(1.0 / 16.0, 12.6 / 16.0, 5.4 / 16.0);
    public static final Vec3 SPOOL_PEG_ACCENT = new Vec3(15.0 / 16.0, 12.6 / 16.0, 5.4 / 16.0);
    public static final Vec3 ACCENT_SHUTTLE_POS = new Vec3(15.0 / 16.0, 4.8 / 16.0, 5.4 / 16.0);
    public static final Vec3 CLOTH_BEAM_CENTER = new Vec3(8.0 / 16.0, 2.4 / 16.0, 8.0 / 16.0);
    public static final Vec3 BEATER_GRIP = new Vec3(8.0 / 16.0, BEATER_Y, BEATER_BACK_Z);

    public static final AABB BOOK_REST_HIT = StationFrame.pxBox(-0.4, 8.2, 3.2, 3.4, 12.2, 7.6);
    public static final AABB SPOOL_PEG_MAIN_HIT = StationFrame.pxBox(-0.6, 11.0, 3.4, 3.2, 15.6, 7.6);
    public static final AABB SPOOL_PEG_ACCENT_HIT = StationFrame.pxBox(12.8, 11.0, 3.4, 16.6, 15.6, 7.6);
    public static final AABB WARP_FIELD_HIT = StationFrame.pxBox(2.2, 3.5, 6.4, 13.8, 14.5, 9.6);
    public static final AABB HEDDLE_BAR_HIT = StationFrame.pxBox(2.0, 9.2, 6.4, 14.0, 13.4, 10.2);
    public static final AABB SHUTTLE_REST_LEFT_HIT = StationFrame.pxBox(0.2, 6.8, 5.4, 3.6, 9.8, 9.8);
    public static final AABB SHUTTLE_REST_RIGHT_HIT = StationFrame.pxBox(12.4, 6.8, 5.4, 15.8, 9.8, 9.8);
    public static final AABB SHED_CHANNEL_HIT = StationFrame.pxBox(1.5, 6.8, 5.6, 14.5, 10.0, 10.0);
    public static final AABB ACCENT_SHUTTLE_HIT = StationFrame.pxBox(12.8, 2.6, 3.4, 16.6, 6.6, 7.6);
    public static final AABB BEATER_BAR_HIT = StationFrame.pxBox(2.0, 5.2, 5.4, 14.0, 8.2, 10.6);
    public static final AABB CLOTH_BEAM_HIT = StationFrame.pxBox(2.0, 1.0, 5.6, 14.0, 5.2, 10.4);

    public static double shuttleProgressFromLocalX(double localX) {
        return Math.max(0.0, Math.min(1.0, (localX - SHUTTLE_LEFT_X) / (SHUTTLE_RIGHT_X - SHUTTLE_LEFT_X)));
    }

    public static Vec3 shuttlePos(double progress, boolean shedOpen) {
        double p = Math.max(0.0, Math.min(1.0, progress));
        double x = SHUTTLE_LEFT_X + (SHUTTLE_RIGHT_X - SHUTTLE_LEFT_X) * p;
        return new Vec3(x, SHUTTLE_Y + (shedOpen ? 0.0 : -0.015), SHUTTLE_Z);
    }

    public static double beaterPullFromLocalZ(double localZ) {
        return Math.max(0.0, Math.min(1.0, (BEATER_BACK_Z - localZ) / (BEATER_BACK_Z - BEATER_FRONT_Z)));
    }
}
