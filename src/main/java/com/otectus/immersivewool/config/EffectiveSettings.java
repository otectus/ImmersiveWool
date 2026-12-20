package com.otectus.immersivewool.config;

import com.otectus.immersivewool.harvest.HarvestOwnership;
import com.otectus.immersivewool.minigame.Craftsmanship;
import com.otectus.immersivewool.minigame.SimMath;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The gameplay values previews, JEI and the guide depend on, as one immutable snapshot. The server builds it from
 * {@link ServerConfig}; clients hold the last copy the server sent, so every displayed cost matches what the server
 * will charge.
 */
public record EffectiveSettings(double washTimeMultiplier, double dryTimeMultiplier, double dyeTimeMultiplier,
                                int activeBatchUnits, int maxBonusPercent, int maxAssistPermille,
                                boolean allowRelaxedMode, boolean passiveProcessing, boolean unraveling,
                                boolean extraStepsImports, boolean allowApproximateExternalColors,
                                boolean replaceStringToWool, int experience, String acquisitionMode,
                                String harvestOwnerSetting, HarvestOwnership.Status ownerStatus, String ownerDetail) {
    /** What a client assumes before the server's first sync: the shipped defaults. */
    public static final EffectiveSettings DEFAULTS = new EffectiveSettings(1.0, 1.0, 1.0, 16, 25, 1500, true, true,
            true, true, false, false, 0, "REPLACE_SUPPORTED", "AUTO", HarvestOwnership.Status.ACTIVE, "");

    private static volatile EffectiveSettings client = DEFAULTS;
    private static volatile EffectiveSettings server;

    /** The current server-side snapshot (rebuilt after config loads and reloads). */
    public static EffectiveSettings server() {
        EffectiveSettings s = server;
        if (s == null) {
            s = fromConfig();
            server = s;
        }
        return s;
    }

    public static void invalidateServer() {
        server = null;
    }

    public static EffectiveSettings client() {
        return client;
    }

    public static void setClient(EffectiveSettings settings) {
        client = settings;
    }

    /** The snapshot for the given logical side. */
    public static EffectiveSettings of(boolean clientSide) {
        return clientSide ? client : server();
    }

    private static EffectiveSettings fromConfig() {
        if (!ServerConfig.SPEC.isLoaded()) return DEFAULTS;
        HarvestOwnership.Resolution owner = HarvestOwnership.resolution();
        return new EffectiveSettings(ServerConfig.WASH_TIME_MULTIPLIER.get(), ServerConfig.DRY_TIME_MULTIPLIER.get(),
                ServerConfig.DYE_TIME_MULTIPLIER.get(), Math.max(1, Math.min(16, ServerConfig.ACTIVE_BATCH_UNITS.get())),
                Math.max(0, Math.min(Craftsmanship.MAX_BONUS_PERCENT_CAP, ServerConfig.MAX_BONUS_PERCENT.get())),
                SimMath.clampAssist((int) Math.round(ServerConfig.MAX_TIMING_ASSIST.get() * 1000)),
                ServerConfig.ALLOW_RELAXED_MODE.get(), ServerConfig.PASSIVE_PROCESSING.get(), ServerConfig.UNRAVELING.get(),
                ServerConfig.EXTRA_STEPS_IMPORTS.get(), ServerConfig.ALLOW_APPROXIMATE_EXTERNAL_COLORS.get(),
                ServerConfig.REPLACE_STRING_TO_WOOL.get(), ServerConfig.EXPERIENCE.get(),
                ServerConfig.ACQUISITION_MODE.get().name(), ServerConfig.HARVEST_OWNER.get().name(),
                owner.status(), owner.detail());
    }

    /** Server-approved assistance for a client request (per-mille). Relaxed mode asks for the cap. */
    public int approveAssist(int requestedPermille, boolean relaxed) {
        int request = relaxed && allowRelaxedMode ? maxAssistPermille : requestedPermille;
        return Math.max(SimMath.ASSIST_NONE, Math.min(maxAssistPermille, request));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(washTimeMultiplier);
        buf.writeDouble(dryTimeMultiplier);
        buf.writeDouble(dyeTimeMultiplier);
        buf.writeVarInt(activeBatchUnits);
        buf.writeVarInt(maxBonusPercent);
        buf.writeVarInt(maxAssistPermille);
        buf.writeBoolean(allowRelaxedMode);
        buf.writeBoolean(passiveProcessing);
        buf.writeBoolean(unraveling);
        buf.writeBoolean(extraStepsImports);
        buf.writeBoolean(allowApproximateExternalColors);
        buf.writeBoolean(replaceStringToWool);
        buf.writeVarInt(experience);
        buf.writeUtf(acquisitionMode, 32);
        buf.writeUtf(harvestOwnerSetting, 32);
        buf.writeEnum(ownerStatus);
        buf.writeUtf(ownerDetail, 256);
    }

    public static EffectiveSettings read(FriendlyByteBuf buf) {
        return new EffectiveSettings(clampMultiplier(buf.readDouble()), clampMultiplier(buf.readDouble()),
                clampMultiplier(buf.readDouble()), Math.max(1, Math.min(16, buf.readVarInt())),
                Math.max(0, Math.min(Craftsmanship.MAX_BONUS_PERCENT_CAP, buf.readVarInt())),
                SimMath.clampAssist(buf.readVarInt()), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readUtf(32),
                buf.readUtf(32), buf.readEnum(HarvestOwnership.Status.class), buf.readUtf(256));
    }

    private static double clampMultiplier(double value) {
        return Double.isFinite(value) ? Math.max(0.1, Math.min(10.0, value)) : 1.0;
    }
}
