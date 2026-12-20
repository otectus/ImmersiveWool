package com.otectus.immersivewool.station;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Physical geometry and interactive targets for the 4-lane Drying Rack workstation.
 *
 * <p>Matches {@link Slots#RACK_LANES} and {@code StationRenderers.DryingRack} where rails sit at
 * {@code barY = (13.5 - lane * 3.5) / 16}.
 */
public final class RackGeometry {
    private RackGeometry() {}

    public static final int LANE_COUNT = Slots.RACK_LANES; // 4

    public static final double[] LANE_BAR_Y = {
            13.5 / 16.0,
            10.0 / 16.0,
            6.5 / 16.0,
            3.0 / 16.0
    };

    public static final double CENTER_X = 8.0 / 16.0;
    public static final double BAR_Z = 7.0 / 16.0;

    public static final AABB[] LANE_HITS = {
            StationFrame.pxBox(1.5, 11.8, 3.0, 14.5, 15.2, 11.5),
            StationFrame.pxBox(1.5, 8.3, 3.0, 14.5, 11.7, 11.5),
            StationFrame.pxBox(1.5, 4.8, 3.0, 14.5, 8.2, 11.5),
            StationFrame.pxBox(1.5, 1.2, 3.0, 14.5, 4.7, 11.5)
    };

    public static Vec3 laneAnchor(int lane) {
        int clamped = Math.max(0, Math.min(LANE_COUNT - 1, lane));
        return new Vec3(CENTER_X, LANE_BAR_Y[clamped], BAR_Z);
    }

    public static int laneForLocalY(double localY) {
        if (localY >= 11.75 / 16.0) return 0;
        if (localY >= 8.25 / 16.0) return 1;
        if (localY >= 4.75 / 16.0) return 2;
        return 3;
    }
}
