package com.otectus.immersivewool.client.station;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.station.StationFrame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Data-driven camera shot presets for each workstation task, rotated with station facing
 * and tested for wall, ceiling, and neighbor equipment clearance before committing.
 */
public final class StationShots implements ResourceManagerReloadListener {
    public static final StationShots INSTANCE = new StationShots();
    private static final ResourceLocation SHOTS_LOCATION = ImmersiveWool.id("station_shots.json");
    private static final Gson GSON = new Gson();

    public record ShotPose(Vec3 localPos, Vec3 localLook, float fov) {}
    public record ShotPreset(ShotPose preferred, ShotPose compact) {}
    public record ResolvedShot(Vec3 worldPos, float yaw, float pitch, float fov, boolean compact, boolean obstructedFallback) {}

    private static final ShotPreset DEFAULT_PRESET = new ShotPreset(
            new ShotPose(new Vec3(0.5, 1.24, -0.78), new Vec3(0.5, 0.56, 0.46), 58f),
            new ShotPose(new Vec3(0.5, 1.02, -0.44), new Vec3(0.5, 0.56, 0.46), 66f)
    );

    private volatile Map<String, ShotPreset> presets = defaultPresets();

    private StationShots() {}

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<String, ShotPreset> loaded = new HashMap<>(defaultPresets());
        try {
            var resOpt = manager.getResource(SHOTS_LOCATION);
            if (resOpt.isPresent()) {
                Resource res = resOpt.get();
                try (var reader = new InputStreamReader(res.open(), StandardCharsets.UTF_8)) {
                    JsonObject root = GSON.fromJson(reader, JsonObject.class);
                    if (root != null) {
                        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                            if (!entry.getValue().isJsonObject()) continue;
                            JsonObject obj = entry.getValue().getAsJsonObject();
                            ShotPose pref = parsePose(obj.getAsJsonObject("preferred"), DEFAULT_PRESET.preferred);
                            ShotPose comp = parsePose(obj.getAsJsonObject("compact"), DEFAULT_PRESET.compact);
                            loaded.put(entry.getKey(), new ShotPreset(pref, comp));
                        }
                    }
                }
            }
        } catch (Exception e) {
            ImmersiveWool.LOGGER.warn("Failed to load {}: {}", SHOTS_LOCATION, e.getMessage());
        }
        presets = Map.copyOf(loaded);
    }

    public ShotPreset get(String key) {
        ShotPreset found = presets.get(key);
        return found != null ? found : presets.getOrDefault("default", DEFAULT_PRESET);
    }

    /**
     * Resolves preferred -> compact -> player-view fallback for the given station pose.
     * Never clips inside walls/ceilings or hides obstructing blocks.
     */
    public ResolvedShot resolve(Level level, BlockPos stationPos, Direction facing, String shotKey,
                                @Nullable Entity viewer, Vec3 playerEyePos, float playerYaw, float playerPitch, float baseFov) {
        ShotPreset preset = get(shotKey);

        ResolvedShot pref = tryPose(level, stationPos, facing, preset.preferred, viewer, false);
        if (pref != null) return pref;

        ResolvedShot comp = tryPose(level, stationPos, facing, preset.compact, viewer, true);
        if (comp != null) return comp;

        return new ResolvedShot(playerEyePos, playerYaw, playerPitch, baseFov, true, true);
    }

    @Nullable
    private static ResolvedShot tryPose(Level level, BlockPos stationPos, Direction facing,
                                        ShotPose pose, @Nullable Entity viewer, boolean compact) {
        Vec3 worldCam = StationFrame.localToWorld(stationPos, facing, pose.localPos);
        Vec3 worldLook = StationFrame.localToWorld(stationPos, facing, pose.localLook);
        if (!isClearCameraSpot(level, stationPos, worldCam, worldLook, viewer)) {
            return null;
        }
        Vec3 delta = worldLook.subtract(worldCam);
        double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(delta.y, Math.max(1.0e-5, horiz))));
        return new ResolvedShot(worldCam, yaw, pitch, pose.fov, compact, false);
    }

    public static boolean isClearCameraSpot(Level level, BlockPos stationPos, Vec3 camPos, Vec3 lookTarget, @Nullable Entity viewer) {
        if (level == null) return true;
        AABB camBox = AABB.ofSize(camPos, 0.24, 0.24, 0.24);
        if (!level.noCollision(null, camBox)) {
            return false;
        }
        BlockHitResult sight = level.clip(new ClipContext(
                camPos, lookTarget, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer
        ));
        return sight.getType() == HitResult.Type.MISS || sight.getBlockPos().equals(stationPos);
    }

    private static ShotPose parsePose(@Nullable JsonObject obj, ShotPose fallback) {
        if (obj == null) return fallback;
        Vec3 pos = parseVec(obj.get("pos"), fallback.localPos);
        Vec3 look = parseVec(obj.get("look"), fallback.localLook);
        float fov = obj.has("fov") ? Math.max(35f, Math.min(90f, obj.get("fov").getAsFloat())) : fallback.fov;
        return new ShotPose(pos, look, fov);
    }

    private static Vec3 parseVec(@Nullable JsonElement el, Vec3 fallback) {
        if (el == null || !el.isJsonArray() || el.getAsJsonArray().size() < 3) return fallback;
        var arr = el.getAsJsonArray();
        return new Vec3(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble());
    }

    private static Map<String, ShotPreset> defaultPresets() {
        Map<String, ShotPreset> map = new HashMap<>();
        map.put("wheel_card", new ShotPreset(
                new ShotPose(new Vec3(0.54, 1.18, -0.46), new Vec3(0.54, 0.16, 0.50), 56f),
                new ShotPose(new Vec3(0.54, 0.96, -0.22), new Vec3(0.54, 0.16, 0.50), 64f)));
        map.put("wheel_spin", new ShotPreset(
                new ShotPose(new Vec3(0.98, 1.22, -0.72), new Vec3(0.56, 0.65, 0.36), 55f),
                new ShotPose(new Vec3(0.78, 1.06, -0.44), new Vec3(0.56, 0.65, 0.36), 64f)));
        map.put("loom", new ShotPreset(
                new ShotPose(new Vec3(0.50, 0.88, -0.92), new Vec3(0.50, 0.54, 0.50), 54f),
                new ShotPose(new Vec3(0.50, 0.80, -0.52), new Vec3(0.50, 0.54, 0.50), 66f)));
        map.put("tub", new ShotPreset(
                new ShotPose(new Vec3(0.50, 1.16, -0.52), new Vec3(0.50, 0.36, 0.48), 58f),
                new ShotPose(new Vec3(0.50, 0.96, -0.28), new Vec3(0.50, 0.36, 0.48), 66f)));
        map.put("rack", new ShotPreset(
                new ShotPose(new Vec3(0.50, 1.04, -0.88), new Vec3(0.50, 0.64, 0.48), 56f),
                new ShotPose(new Vec3(0.50, 0.96, -0.50), new Vec3(0.50, 0.64, 0.48), 64f)));
        map.put("default", DEFAULT_PRESET);
        return map;
    }
}
