package com.otectus.immersivewool.harvest;

import com.otectus.immersivewool.compat.extrasteps.ExtraStepsAdapter;
import com.otectus.immersivewool.config.ServerConfig;

import java.util.Optional;

/**
 * Resolves who converts sheep harvests (spec 10 and 11). Two independent settings, {@code acquisition.mode} and
 * {@code compat.harvestOwner}, plus detection of a known competing processor. The result is cached and recomputed
 * after config loads; it never rewrites another mod's configuration and never relies on event priority.
 */
public final class HarvestOwnership {
    public enum Status {
        /** Immersive Wool converts supported harvests. */
        ACTIVE,
        /** {@code acquisition.mode = COEXIST}: harvests are left as the game and other mods produce them. */
        COEXIST,
        /** {@code compat.harvestOwner = EXTERNAL}. */
        EXTERNAL,
        /** AUTO deferred to a detected competing processor. */
        DELEGATED,
        /** IMMERSIVE_WOOL was requested but the competitor's own conversion could not be verified off. */
        CONFLICT;

        public String translationKey() {
            return "owner.immersive_wool." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record Resolution(Status status, String detail) {
        public boolean converts() {
            return status == Status.ACTIVE;
        }
    }

    private static volatile Resolution cached;

    public static Resolution resolution() {
        Resolution r = cached;
        if (r == null) {
            r = resolve();
            cached = r;
        }
        return r;
    }

    public static void invalidate() {
        cached = null;
    }

    private static Resolution resolve() {
        boolean loaded = ServerConfig.SPEC.isLoaded();
        ServerConfig.AcquisitionMode mode = loaded ? ServerConfig.ACQUISITION_MODE.get() : ServerConfig.AcquisitionMode.REPLACE_SUPPORTED;
        ServerConfig.HarvestOwner owner = loaded ? ServerConfig.HARVEST_OWNER.get() : ServerConfig.HarvestOwner.AUTO;
        if (mode == ServerConfig.AcquisitionMode.COEXIST) {
            return new Resolution(Status.COEXIST, "acquisition.mode = COEXIST: harvests keep their original drops");
        }
        if (owner == ServerConfig.HarvestOwner.EXTERNAL) {
            return new Resolution(Status.EXTERNAL, "compat.harvestOwner = EXTERNAL: another mod or the game owns sheep drops");
        }
        boolean extraSteps = ExtraStepsAdapter.isLoaded();
        if (!extraSteps) return new Resolution(Status.ACTIVE, "no competing wool processor detected");
        Optional<Boolean> skip = ExtraStepsAdapter.skipWoolProcess();
        String version = ExtraStepsAdapter.version();
        if (owner == ServerConfig.HarvestOwner.AUTO) {
            String upstream = skip.map(s -> s
                            ? "its wool processing is disabled (skipWoolProcess = true): no upstream raw source confirmed"
                            : "it converts wool itself")
                    .orElse("its wool setting could not be read");
            return new Resolution(Status.DELEGATED, "Extra Steps " + version + " detected; harvest conversion delegated (" + upstream + ")");
        }
        if (skip.orElse(false)) {
            return new Resolution(Status.ACTIVE, "Extra Steps " + version + " has skipWoolProcess = true (read once from its loaded config); "
                    + "this Extra Steps build is not a verified release");
        }
        return new Resolution(Status.CONFLICT, "compat.harvestOwner = IMMERSIVE_WOOL, but Extra Steps " + version
                + (skip.isPresent() ? " still converts wool (set its Processing_Chains.skipWoolProcess = true)" : " wool setting could not be verified")
                + "; source takeover stays inactive");
    }

    private HarvestOwnership() {}
}
