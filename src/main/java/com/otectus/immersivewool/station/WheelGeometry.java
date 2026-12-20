package com.otectus.immersivewool.station;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Physical geometry and target zones for the Spinning Wheel workstation.
 *
 * <p>All coordinates live in north-facing station local space ({@code [0, 1]^3},
 * front facing {@code -Z}):
 * <ul>
 *   <li>Drive wheel sits on the rear-left upright {@code (5, 9, 11.5)} px.</li>
 *   <li>Flyer and bobbin sit front-left {@code (6.5, 11.25, 5.0)} px.</li>
 *   <li>Distaff post sits front-right {@code (12.5, 2..11.8, 5.0)} px.</li>
 *   <li>Bench surface {@code y = 2 px} acts as the built-in carding pad with
 *       a resting cradle for the hand carders at front-left.</li>
 * </ul>
 */
public final class WheelGeometry {
    private WheelGeometry() {}

    public static final int CLUMP_ROWS = 3;
    public static final int CLUMP_COLS = 4;
    public static final int CLUMP_COUNT = CLUMP_ROWS * CLUMP_COLS;

    public static final double BENCH_TOP_Y = 2.0 / 16.0;
    public static final double WHEEL_HUB_X = 5.0 / 16.0;
    public static final double WHEEL_HUB_Y = 9.0 / 16.0;
    public static final double WHEEL_HUB_Z = 11.5 / 16.0;
    public static final double WHEEL_RADIUS = 4.62 / 16.0;

    public static final Vec3 BOBBIN_CENTER = new Vec3(6.5 / 16.0, 11.25 / 16.0, 5.0 / 16.0);
    public static final Vec3 ORIFICE_POS = new Vec3(6.5 / 16.0, 11.25 / 16.0, 3.3 / 16.0);
    public static final Vec3 DISTAFF_BASE = new Vec3(12.5 / 16.0, 2.0 / 16.0, 5.0 / 16.0);
    public static final Vec3 DISTAFF_TIP = new Vec3(12.5 / 16.0, 11.8 / 16.0, 5.0 / 16.0);
    public static final Vec3 FIBER_EXIT_POS = new Vec3(11.9 / 16.0, 9.6 / 16.0, 4.9 / 16.0);
    public static final Vec3 CARDER_REST_POS = new Vec3(2.8 / 16.0, 2.55 / 16.0, 3.2 / 16.0);
    public static final Vec3 TREADLE_PIVOT = new Vec3(9.0 / 16.0, 1.15 / 16.0, 3.0 / 16.0);

    /** Draw corridor origin & unit direction pointing from the orifice toward the drafting hand. */
    public static final Vec3 DRAW_ORIGIN = new Vec3(9.4 / 16.0, 10.2 / 16.0, 3.4 / 16.0);
    public static final Vec3 DRAW_DIR = new Vec3(0.45, -0.06, -0.89).normalize();
    public static final double DRAW_PLANE_Y = 0.66;
    public static final double MAX_DRAW_BLOCKS = 0.65;

    /** Generous interactive targets (client ray-hit and server zone mapping). */
    public static final AABB CARDING_PAD_HIT = StationFrame.pxBox(3.4, 1.4, 3.2, 13.8, 4.6, 12.6);
    public static final AABB CARDER_REST_HIT = StationFrame.pxBox(0.8, 1.4, 1.2, 4.4, 4.2, 5.0);
    public static final AABB ROLAG_ROLL_HIT = StationFrame.pxBox(11.0, 1.6, 3.4, 15.2, 5.0, 12.6);
    public static final AABB WHEEL_RIM_HIT = StationFrame.pxBox(0.6, 3.8, 7.4, 9.2, 14.6, 15.6);
    public static final AABB BOBBIN_HIT = StationFrame.pxBox(4.0, 8.8, 2.6, 9.2, 13.8, 7.4);
    public static final AABB DISTAFF_HIT = StationFrame.pxBox(10.4, 5.2, 2.8, 14.8, 13.8, 7.2);
    public static final AABB TREADLE_HIT = StationFrame.pxBox(6.2, 0.0, 1.0, 11.8, 2.6, 6.2);
    public static final AABB DRAW_CORRIDOR_HIT = StationFrame.pxBox(4.0, 5.0, -5.5, 16.5, 14.8, 6.5);

    /** Position of a clump cell in the 3x4 carding pad matrix (north-facing local coords). */
    public static Vec3 clumpLocalPos(int row, int col) {
        double lx = (4.6 + col * 2.15) / 16.0;
        double lz = (4.8 + row * 2.35) / 16.0;
        return new Vec3(lx, BENCH_TOP_Y + 0.025, lz);
    }

    /** Computes clamping-safe normalized draw amount [0, 1] from a station-local pointer location. */
    public static double computeDrawNormalized(Vec3 localPoint) {
        Vec3 delta = localPoint.subtract(DRAW_ORIGIN);
        double along = delta.dot(DRAW_DIR);
        return Math.max(0.0, Math.min(1.0, along / MAX_DRAW_BLOCKS));
    }

    /** World/station-local anchor position of the drafting hand for a given normalized draw [0, 1]. */
    public static Vec3 handPosForDraw(double normalizedDraw, double slackBow) {
        double clamped = Math.max(0.0, Math.min(1.0, normalizedDraw));
        return DRAW_ORIGIN.add(DRAW_DIR.scale(clamped * MAX_DRAW_BLOCKS))
                .add(0.0, -slackBow * 0.08, 0.0);
    }
}
