package com.otectus.immersivewool.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Presentation and accessibility preferences. Nothing here changes server rules or rewards. */
public final class ClientConfig {
    public enum HoldMode { HOLD, TOGGLE }
    public enum FocusCameraMode { CINEMATIC, REDUCED_MOTION, STATIONARY }
    public enum HandVisibility { HANDS_AND_TOOLS, TOOLS_ONLY }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<FocusCameraMode> FOCUS_CAMERA_MODE;
    public static final ForgeConfigSpec.EnumValue<HandVisibility> HAND_VISIBILITY;
    public static final ForgeConfigSpec.BooleanValue SHOW_FOCUS_HINTS;
    public static final ForgeConfigSpec.BooleanValue HOLD_TO_REPEAT_WEAVING;
    public static final ForgeConfigSpec.DoubleValue DRAG_SENSITIVITY;
    public static final ForgeConfigSpec.BooleanValue CAMERA_FOV_DAMPENING;
    public static final ForgeConfigSpec.DoubleValue TARGET_ASSIST_MARGIN;
    public static final ForgeConfigSpec.ConfigValue<String> LAST_WEAVE_PATTERN;
    public static final ForgeConfigSpec.ConfigValue<String> LAST_WEAVE_STYLE;

    public static final ForgeConfigSpec.EnumValue<HoldMode> HOLD_MODE;
    public static final ForgeConfigSpec.BooleanValue SINGLE_ACTION_WEAVING;
    public static final ForgeConfigSpec.BooleanValue MOUSE_CONTROLS;
    public static final ForgeConfigSpec.DoubleValue REQUESTED_ASSIST;
    public static final ForgeConfigSpec.BooleanValue RELAXED_MODE;
    public static final ForgeConfigSpec.BooleanValue HIGH_CONTRAST;
    public static final ForgeConfigSpec.DoubleValue MARKER_SCALE;
    public static final ForgeConfigSpec.BooleanValue REDUCED_MOTION;
    public static final ForgeConfigSpec.DoubleValue STATION_VOLUME;
    public static final ForgeConfigSpec.DoubleValue SESSION_VOLUME;
    public static final ForgeConfigSpec.BooleanValue SHOW_HINTS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("focus");
        FOCUS_CAMERA_MODE = b.comment("Camera framing when focusing a station: CINEMATIC (gentle glide), REDUCED_MOTION (snap without glide), STATIONARY (keep player camera).")
                .defineEnum("focusCameraMode", FocusCameraMode.CINEMATIC);
        HAND_VISIBILITY = b.comment("Visible operator limbs in station focus.")
                .defineEnum("handVisibility", HandVisibility.HANDS_AND_TOOLS);
        SHOW_FOCUS_HINTS = b.comment("Show contextual one-line action hints during station focus.")
                .define("showFocusHints", true);
        HOLD_TO_REPEAT_WEAVING = b.comment("Allow holding or toggling Repeat on the loom for established plain rows.")
                .define("holdToRepeatWeaving", true);
        DRAG_SENSITIVITY = b.comment("Multiplier for drag/draw gestures in focus view.")
                .defineInRange("dragSensitivity", 1.0, 0.25, 3.0);
        CAMERA_FOV_DAMPENING = b.comment("Slightly calm FOV transitions inside station focus.")
                .define("cameraFovDampening", true);
        TARGET_ASSIST_MARGIN = b.comment("Interactive target hitbox generosity multiplier inside station focus.")
                .defineInRange("targetAssistMargin", 1.0, 1.0, 1.75);
        LAST_WEAVE_PATTERN = b.comment("Remembered last selected weaving pattern recipe ID.")
                .define("lastWeavePattern", "");
        LAST_WEAVE_STYLE = b.comment("Remembered last selected weave style (tabby, twill, herringbone).")
                .define("lastWeaveStyle", "tabby");
        b.pop();

        b.push("controls");
        HOLD_MODE = b.comment("HOLD: keep Card/Feed pressed. TOGGLE: press once to start, again to stop.")
                .defineEnum("holdMode", HoldMode.HOLD);
        SINGLE_ACTION_WEAVING = b.comment("Reduced-input weaving: one Work key performs whichever action the loom shows. Same windows and score.")
                .define("singleActionWeaving", false);
        MOUSE_CONTROLS = b.comment("Allow the mouse buttons as equivalents of the session keys (left = main action, right = Pack).")
                .define("mouseControls", true);
        b.pop();
        b.push("assistance");
        REQUESTED_ASSIST = b.comment("Timing/control assistance to request (1.0 = none). The server caps it; the effective value is shown in sessions.")
                .defineInRange("requestedAssist", 1.0, 1.0, 1.5);
        RELAXED_MODE = b.comment("Request the server's maximum assistance (when the server allows relaxed mode).")
                .define("relaxedMode", false);
        b.pop();
        b.push("presentation");
        HIGH_CONTRAST = b.comment("High-contrast session and station panels.").define("highContrast", false);
        MARKER_SCALE = b.comment("Size of timing and target markers.").defineInRange("markerScale", 1.0, 1.0, 2.0);
        REDUCED_MOTION = b.comment("Calmer station animations and no screen-space motion in sessions.").define("reducedMotion", false);
        SHOW_HINTS = b.comment("Show first-use explanations (carding, the shed) and next-step hints.").define("showHints", true);
        b.pop();
        b.push("sound");
        STATION_VOLUME = b.comment("Volume of station sounds heard from the world.").defineInRange("stationVolume", 1.0, 0.0, 1.0);
        SESSION_VOLUME = b.comment("Volume of spinning and weaving cues. Sound is never required to succeed.").defineInRange("sessionVolume", 1.0, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    public static <T> T get(ForgeConfigSpec.ConfigValue<T> value, T fallback) {
        if (value == null) return fallback;
        try {
            T resolved = value.get();
            return resolved != null ? resolved : fallback;
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    public static boolean getBoolean(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        return Boolean.TRUE.equals(get(value, fallback));
    }

    public static double getDouble(ForgeConfigSpec.DoubleValue value, double fallback) {
        Double resolved = get(value, fallback);
        return resolved != null ? resolved : fallback;
    }

    private ClientConfig() {}
}
