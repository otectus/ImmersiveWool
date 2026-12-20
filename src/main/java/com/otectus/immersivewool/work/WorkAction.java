package com.otectus.immersivewool.work;

/**
 * Authoritative server-validated workstation intents sent by focused operators.
 * Clients send intents and clamped local parameters; the server computes all
 * material state transitions, quality metrics, and outputs.
 */
public enum WorkAction {
    FOCUS_HEARTBEAT,
    FOCUS_RELEASE,
    OPEN_CLASSIC_MENU,
    COLLECT_READY,
    PICKUP_UNFINISHED,
    INSTALL_HELD,

    // Spinning wheel (carding bench + wheel spinning)
    WHEEL_PLACE_RAW,
    WHEEL_TOGGLE_CARDERS,
    WHEEL_CARD_STROKE,
    WHEEL_ROLL_ROLAG,
    WHEEL_CATCH_LEADER,
    WHEEL_PUSH_RIM,
    WHEEL_DRAW_STEP,
    WHEEL_REJOIN_END,

    // Weaver's loom
    LOOM_SELECT_PATTERN,
    LOOM_SELECT_STYLE,
    LOOM_PLACE_SPOOL,
    LOOM_DRESS_WARP,
    LOOM_TOGGLE_SHED,
    LOOM_PICKUP_SHUTTLE,
    LOOM_SHUTTLE_MOVE,
    LOOM_BEATER_PULL,
    LOOM_TOGGLE_REPEAT,
    LOOM_ROLL_CLOTH,

    // Wash tub
    TUB_FILL_WATER,
    TUB_INSERT_WOOL,
    TUB_STAGE_DYE,
    TUB_CLEAR_DYE,
    TUB_SUBMERGE_STEP,
    TUB_LIFT_DRAIN,
    TUB_TAKE_OUTPUT,

    // Drying rack
    RACK_HANG_LANE,
    RACK_TAKE_LANE
}
