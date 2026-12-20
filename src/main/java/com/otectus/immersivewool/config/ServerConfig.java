package com.otectus.immersivewool.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Per-world gameplay settings (docs/CONFIGURATION.md). Forge syncs this file to clients at login; the effective values
 * that previews depend on are also resent by {@code SyncSettingsPacket} after a config reload. Jobs snapshot every
 * value they use when they start, so edits never change work already in progress.
 */
public final class ServerConfig {
    public enum AcquisitionMode { REPLACE_SUPPORTED, COEXIST }

    public enum HarvestOwner { AUTO, IMMERSIVE_WOOL, EXTERNAL }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue LEASE_IDLE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue MAX_STATION_DISTANCE;

    public static final ForgeConfigSpec.EnumValue<AcquisitionMode> ACQUISITION_MODE;
    public static final ForgeConfigSpec.EnumValue<HarvestOwner> HARVEST_OWNER;
    public static final ForgeConfigSpec.BooleanValue EXTRA_STEPS_IMPORTS;
    public static final ForgeConfigSpec.BooleanValue ALLOW_APPROXIMATE_EXTERNAL_COLORS;
    public static final ForgeConfigSpec.BooleanValue REPLACE_STRING_TO_WOOL;
    public static final ForgeConfigSpec.DoubleValue WASH_TIME_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DRY_TIME_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DYE_TIME_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue ACTIVE_BATCH_UNITS;
    public static final ForgeConfigSpec.IntValue MAX_BONUS_PERCENT;
    public static final ForgeConfigSpec.DoubleValue MAX_TIMING_ASSIST;
    public static final ForgeConfigSpec.BooleanValue ALLOW_RELAXED_MODE;
    public static final ForgeConfigSpec.BooleanValue PASSIVE_PROCESSING;
    public static final ForgeConfigSpec.BooleanValue UNRAVELING;
    public static final ForgeConfigSpec.IntValue EXPERIENCE;
    public static final ForgeConfigSpec.BooleanValue DEBUG_VERBOSE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("acquisition");
        ACQUISITION_MODE = b.comment("REPLACE_SUPPORTED: supported sheep harvests drop same-colour Raw Fleece instead of wool, preserving count.",
                        "COEXIST: Immersive Wool never converts harvests; the workshop still accepts existing fleece and imports.",
                        "Applies to new harvests only; existing materials and jobs are never changed.")
                .defineEnum("mode", AcquisitionMode.REPLACE_SUPPORTED);
        b.pop();

        b.push("compat");
        HARVEST_OWNER = b.comment("Who converts sheep wool harvests. AUTO defers to a known competing wool processor (Extra Steps) when installed.",
                        "IMMERSIVE_WOOL takes ownership only when the competitor's own wool conversion is verified off (Extra Steps: skipWoolProcess = true).",
                        "EXTERNAL never converts harvests. /immersivewool report shows the resolution.")
                .defineEnum("harvestOwner", HarvestOwner.AUTO);
        EXTRA_STEPS_IMPORTS = b.comment("Accept supported Extra Steps wool materials at the first applicable station (one-way, previewed). Harmless when Extra Steps is absent.")
                .define("extraStepsImports", true);
        ALLOW_APPROXIMATE_EXTERNAL_COLORS = b.comment("Allow imported materials with a custom colour to convert to the nearest vanilla colour.",
                        "Requires a manual Start after a visible warning; never happens through unattended automation.")
                .define("allowApproximateExternalColors", false);
        b.pop();

        b.push("recipes");
        REPLACE_STRING_TO_WOOL = b.comment("Route the vanilla 4 string -> 1 white wool crafting recipe through string weaving at the Weaver's Loom.",
                        "The vanilla recipe is removed only while a valid string-weaving recipe is loaded.")
                .define("replaceStringToWool", false);
        b.pop();

        b.push("processing");
        WASH_TIME_MULTIPLIER = b.comment("Multiplies washing recipe durations (built-in: 160 ticks). Snapshotted when a wash starts.")
                .defineInRange("washTimeMultiplier", 1.0, 0.1, 10.0);
        DRY_TIME_MULTIPLIER = b.comment("Multiplies drying recipe work (built-in: 600 work ticks). Snapshotted per lane when it starts.")
                .defineInRange("dryTimeMultiplier", 1.0, 0.1, 10.0);
        DYE_TIME_MULTIPLIER = b.comment("Multiplies dyeing recipe durations (built-in: 120 ticks). Snapshotted when a dye job starts.")
                .defineInRange("dyeTimeMultiplier", 1.0, 0.1, 10.0);
        ACTIVE_BATCH_UNITS = b.comment("Most material units one job may reserve (1 unit = 1 fleece, 1 wool block or 4 yarn). Clamped to 1..16.")
                .defineInRange("activeBatchUnits", 16, 1, 16);
        b.pop();

        b.push("craftsmanship");
        MAX_BONUS_PERCENT = b.comment("Largest extra wool a perfect weaving batch earns, in percent of its guaranteed wool. Clamped to 0..25. Snapshotted at Start.")
                .defineInRange("maxBonusPercent", 25, 0, 25);
        b.pop();

        b.push("accessibility");
        MAX_TIMING_ASSIST = b.comment("Server cap on client-requested timing/control assistance (1.0 = none). The full score and yield stay attainable.")
                .defineInRange("maxTimingAssist", 1.5, 1.0, 1.5);
        ALLOW_RELAXED_MODE = b.comment("Allow players to request relaxed mode: the server's maximum assistance, still player-operated.")
                .define("allowRelaxedMode", true);
        b.pop();

        b.push("automation");
        PASSIVE_PROCESSING = b.comment("Let a Wash Tub with Auto-start enabled begin a valid wash or dye job by itself once its inputs settle.")
                .define("passiveProcessing", true);
        UNRAVELING = b.comment("Let a Spinning Wheel with Auto-start enabled begin unravelling by itself. Fixed, lossy output; no score or progression.")
                .define("unraveling", true);
        b.pop();

        b.push("progression");
        EXPERIENCE = b.comment("Experience points granted per completed spinning or weaving job (0 = none; advancements and yield are the reward).")
                .defineInRange("experience", 0, 0, 100);
        b.pop();

        b.push("debug");
        DEBUG_VERBOSE = b.comment("Bounded diagnostic logging (session lifecycle, reload generations). Never one line per tick.")
                .define("verbose", false);
        b.pop();

        b.push("workshop");
        LEASE_IDLE_SECONDS = b.comment("Seconds before an idle workstation focus lease automatically releases.")
                .defineInRange("leaseIdleSeconds", 120, 15, 3600);
        MAX_STATION_DISTANCE = b.comment("Maximum server reach distance (blocks) while operating a focused station.")
                .defineInRange("maxStationDistance", 5.5, 3.0, 8.0);
        b.pop();

        SPEC = b.build();
    }

    public static int leaseIdleTicks() {
        int sec = 120;
        try {
            if (LEASE_IDLE_SECONDS != null) sec = LEASE_IDLE_SECONDS.get();
        } catch (IllegalStateException ignored) {}
        return Math.max(15, sec) * 20;
    }

    public static double maxStationDistance() {
        double dist = 5.5;
        try {
            if (MAX_STATION_DISTANCE != null) dist = MAX_STATION_DISTANCE.get();
        } catch (IllegalStateException ignored) {}
        return Math.max(3.0, dist);
    }

    private ServerConfig() {}
}
