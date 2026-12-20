package com.otectus.immersivewool.menu;

import org.jetbrains.annotations.Nullable;

/**
 * Station buttons, sent through vanilla's container-button packet: the server only accepts them from the player whose
 * open menu is this station's, so menu identity, reach and spectator checks come for free and are re-checked here.
 */
public enum StationAction {
    START(0),
    CANCEL(1),
    PACKAGE(2),
    TOGGLE_MODE(3),
    TOGGLE_AUTO(4),
    TOGGLE_COMPARATOR(5),
    TAKE_OUTPUT(6),
    TOGGLE_MIX_GRADES(7),
    MODE_SPIN(8),
    MODE_UNRAVEL(9),
    MODE_SORT(10),
    RESUME(11),
    PACKAGE_LANE_0(12),
    PACKAGE_LANE_1(13),
    PACKAGE_LANE_2(14),
    PACKAGE_LANE_3(15),
    RECOVER_HELD(16);

    private final int id;

    StationAction(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    @Nullable
    public static StationAction byId(int id) {
        for (StationAction action : values()) {
            if (action.id == id) return action;
        }
        return null;
    }
}
