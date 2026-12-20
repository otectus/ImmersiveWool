package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.client.StationNotices;
import com.otectus.immersivewool.client.renderer.WorkHands;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.work.WorkAction;
import com.otectus.immersivewool.work.WorkRules;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Coordinates the client hands-on camera shot, input FocusScreen, StationBehavior lifecycle,
 * operator pose sync, and guaranteed clean exit on any interruption.
 */
public final class StationFocus {
    private static final long GLIDE_DURATION_MS = 260L;

    private static boolean active;
    private static BlockPos focusedPos = BlockPos.ZERO;
    private static long focusedInstanceId;
    private static String shotKey = "default";
    private static @Nullable StationBehavior behavior;
    private static @Nullable FocusScreen focusScreen;
    private static final FocusCursor CURSOR = new FocusCursor();

    private static @Nullable StationShots.ResolvedShot targetShot;
    private static Vec3 lerpFromPos = Vec3.ZERO;
    private static float lerpFromYaw;
    private static float lerpFromPitch;
    private static float lerpFromFov = 70f;
    private static long lerpStartMs;
    private static boolean notifiedObstructed;

    private static int tickCounter;
    private static int lastPoseSentTick = -10;
    private static @Nullable WorkArmPose.PoseSpec lastPoseSent;

    private StationFocus() {}

    public static boolean isActive() {
        return active;
    }

    public static BlockPos focusedPos() {
        return focusedPos;
    }

    public static long focusedInstanceId() {
        return focusedInstanceId;
    }

    @Nullable
    public static StationBehavior behavior() {
        return behavior;
    }

    public static FocusCursor cursor() {
        return CURSOR;
    }

    @Nullable
    public static StationBlockEntity focusedStation() {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.level == null) return null;
        if (mc.level.getBlockEntity(focusedPos) instanceof StationBlockEntity st) {
            return st;
        }
        return null;
    }

    public static void enter(BlockPos pos, long instanceId, String initialShot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (!(mc.level.getBlockEntity(pos) instanceof StationBlockEntity station)) return;
        station.syncClientInstanceId(instanceId);

        Vec3 prevPos = active ? cameraPos(1f) : mc.player.getEyePosition(1f);
        float prevYaw = active ? cameraYaw(1f) : mc.player.getViewYRot(1f);
        float prevPitch = active ? cameraPitch(1f) : mc.player.getViewXRot(1f);
        float prevFov = active && targetShot != null ? targetShot.fov() : mc.options.fov().get().floatValue();

        if (active && behavior != null) {
            behavior.onExit(focusedStation());
        }

        active = true;
        focusedPos = pos.immutable();
        focusedInstanceId = instanceId;
        CURSOR.reset();
        behavior = behaviorFor(station);
        shotKey = (initialShot == null || initialShot.isEmpty()) ? behavior.shotKey(station) : initialShot;
        notifiedObstructed = false;
        tickCounter = 0;
        lastPoseSent = null;
        lastPoseSentTick = -10;

        behavior.onEnter(station);

        lerpFromPos = prevPos;
        lerpFromYaw = prevYaw;
        lerpFromPitch = prevPitch;
        lerpFromFov = prevFov;
        resolveTargetShot(station);
        lerpStartMs = isCinematic() ? System.currentTimeMillis() : 0L;

        if (!(mc.screen instanceof FocusScreen)) {
            focusScreen = new FocusScreen();
            mc.setScreen(focusScreen);
        } else {
            focusScreen = (FocusScreen) mc.screen;
        }
        if (mc.getWindow() != null) {
            CURSOR.setPointer(mc.getWindow().getGuiScaledWidth() * 0.5, mc.getWindow().getGuiScaledHeight() * 0.5);
        }
    }

    public static void setShot(String nextShotKey) {
        if (!active || nextShotKey == null || nextShotKey.equals(shotKey)) return;
        StationBlockEntity station = focusedStation();
        if (station == null) return;
        lerpFromPos = cameraPos(1f);
        lerpFromYaw = cameraYaw(1f);
        lerpFromPitch = cameraPitch(1f);
        lerpFromFov = targetShot != null ? targetShot.fov() : 70f;
        shotKey = nextShotKey;
        notifiedObstructed = false;
        resolveTargetShot(station);
        lerpStartMs = isCinematic() ? System.currentTimeMillis() : 0L;
    }

    public static void refreshShotImmediate() {
        if (!active) return;
        StationBlockEntity station = focusedStation();
        if (station == null) return;
        resolveTargetShot(station);
        lerpStartMs = 0L;
    }

    public static void exit(String reason, boolean notifyServer) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        StationBlockEntity st = focusedStation();
        if (behavior != null) {
            behavior.onExit(st);
        }
        WorkSounds.stopWheelLoop(focusedPos);
        WorkHands.clearQueue();

        BlockPos closingPos = focusedPos;
        long closingInst = focusedInstanceId;

        active = false;
        focusedPos = BlockPos.ZERO;
        focusedInstanceId = 0L;
        behavior = null;
        targetShot = null;
        CURSOR.reset();

        if (notifyServer && mc.getConnection() != null) {
            ClientWork.send(closingPos, closingInst, WorkAction.FOCUS_RELEASE, 0, 0f, 0f, 0f, 0f, reason);
        }
        if (mc.screen instanceof FocusScreen) {
            focusScreen = null;
            mc.setScreen(null);
            if (mc.mouseHandler != null) {
                mc.mouseHandler.grabMouse();
            }
        } else {
            focusScreen = null;
        }
    }

    public static void forceClear() {
        exit("clear", false);
    }

    public static void tick() {
        ClientWork.tickPrune();
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        boolean unfocused = !com.otectus.immersivewool.client.session.SessionInput.automationDriven && !mc.isWindowActive();
        if (unfocused || mc.player == null || !mc.player.isAlive() || mc.player.hurtTime > 0 || mc.level == null) {
            exit("interrupted", true);
            return;
        }
        if (mc.screen != focusScreen) {
            exit("screen_changed", true);
            return;
        }
        if (!(mc.level.getBlockEntity(focusedPos) instanceof StationBlockEntity station) || station.isRemoved()) {
            exit("station_removed", false);
            return;
        }
        if (station.instanceId() != focusedInstanceId && station.instanceId() != 0L && focusedInstanceId != 0L) {
            exit("instance_changed", true);
            return;
        }

        double maxReach = WorkRules.maxReach() + 1.0;
        if (mc.player.getEyePosition().distanceToSqr(focusedPos.getX() + 0.5, focusedPos.getY() + 0.5, focusedPos.getZ() + 0.5) > maxReach * maxReach) {
            exit("distance", true);
            return;
        }

        if (behavior != null) {
            String desired = behavior.shotKey(station);
            if (desired != null && !desired.equals(shotKey)) {
                setShot(desired);
            }
            PointerRay.Ray ray = PointerRay.rayForGui(CURSOR.pointerX(), CURSOR.pointerY());
            behavior.tick(station, ray, CURSOR);

            WorkArmPose.PoseSpec pose = behavior.currentHandPose(station);
            if (pose != null && (tickCounter - lastPoseSentTick >= 2)
                    && (!pose.equals(lastPoseSent) || tickCounter - lastPoseSentTick >= 10)) {
                ClientWork.sendPose(focusedPos, focusedInstanceId, pose);
                lastPoseSent = pose;
                lastPoseSentTick = tickCounter;
            }
        }

        if (++tickCounter % 20 == 0) {
            ClientWork.send(focusedPos, focusedInstanceId, WorkAction.FOCUS_HEARTBEAT);
        }
    }

    public static boolean overrideCamera() {
        if (!active || targetShot == null) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null && !mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        if (ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC)
                == ClientConfig.FocusCameraMode.STATIONARY) {
            return false;
        }
        return !targetShot.obstructedFallback();
    }

    public static boolean suppressViewBob() {
        return overrideCamera();
    }

    public static Vec3 cameraPos(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (targetShot == null || !overrideCamera()) {
            return mc.player != null ? mc.player.getEyePosition(partialTick) : Vec3.ZERO;
        }
        float alpha = glideAlpha();
        return lerpFromPos.lerp(targetShot.worldPos(), alpha);
    }

    public static float cameraYaw(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (targetShot == null || !overrideCamera()) {
            return mc.player != null ? mc.player.getViewYRot(partialTick) : 0f;
        }
        float alpha = glideAlpha();
        return Mth.rotLerp(alpha, lerpFromYaw, targetShot.yaw());
    }

    public static float cameraPitch(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (targetShot == null || !overrideCamera()) {
            return mc.player != null ? mc.player.getViewXRot(partialTick) : 0f;
        }
        float alpha = glideAlpha();
        return Mth.lerp(alpha, lerpFromPitch, targetShot.pitch());
    }

    public static double cameraFov(double vanillaFov) {
        if (!overrideCamera() || targetShot == null
                || !ClientConfig.getBoolean(ClientConfig.CAMERA_FOV_DAMPENING, true)) {
            return vanillaFov;
        }
        return Mth.lerp(glideAlpha(), lerpFromFov, targetShot.fov());
    }

    public static void switchToNearbyStation() {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.level == null || mc.player == null || mc.gameMode == null) return;
        BlockPos origin = mc.player.blockPosition();
        List<StationBlockEntity> candidates = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-4, -2, -4), origin.offset(4, 2, 4))) {
            if (p.equals(focusedPos)) continue;
            if (mc.level.getBlockEntity(p) instanceof StationBlockEntity st) {
                double d2 = mc.player.getEyePosition().distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
                if (d2 <= WorkRules.maxReach() * WorkRules.maxReach()) {
                    candidates.add(st);
                }
            }
        }
        if (candidates.isEmpty()) {
            StationNotices.push("immersive_wool.notice.no_nearby_station", "", false);
            return;
        }
        candidates.sort(Comparator.comparingDouble(st ->
                mc.player.getEyePosition().distanceToSqr(st.getBlockPos().getX() + 0.5, st.getBlockPos().getY() + 0.5, st.getBlockPos().getZ() + 0.5)));
        StationBlockEntity next = candidates.get(0);
        InteractionHand switchHand = mc.player.getMainHandItem().isEmpty() ? InteractionHand.MAIN_HAND
                : (mc.player.getOffhandItem().isEmpty() ? InteractionHand.OFF_HAND : null);
        if (switchHand == null) {
            StationNotices.push("immersive_wool.notice.empty_hand_to_switch", "", true);
            return;
        }
        BlockPos nextPos = next.getBlockPos().immutable();
        exit("switch", true);
        mc.gameMode.useItemOn(mc.player, switchHand, new BlockHitResult(
                Vec3.atCenterOf(nextPos), Direction.UP, nextPos, false));
    }

    private static void resolveTargetShot(StationBlockEntity station) {
        Minecraft mc = Minecraft.getInstance();
        Level level = station.getLevel();
        if (level == null || mc.player == null) return;
        BlockState state = station.getBlockState();
        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : Direction.NORTH;
        float baseFov = mc.options.fov().get().floatValue();
        targetShot = StationShots.INSTANCE.resolve(
                level, station.getBlockPos(), facing, shotKey, mc.player,
                mc.player.getEyePosition(1f), mc.player.getViewYRot(1f), mc.player.getViewXRot(1f), baseFov
        );
        if (targetShot.obstructedFallback() && !notifiedObstructed
                && ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC)
                != ClientConfig.FocusCameraMode.STATIONARY) {
            notifiedObstructed = true;
            StationNotices.push("immersive_wool.notice.shot_obstructed", "", false);
        }
    }

    private static float glideAlpha() {
        if (!isCinematic() || lerpStartMs == 0L) return 1.0f;
        float raw = Math.max(0f, Math.min(1f, (System.currentTimeMillis() - lerpStartMs) / (float) GLIDE_DURATION_MS));
        return raw * raw * (3f - 2f * raw);
    }

    private static boolean isCinematic() {
        return ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC)
                == ClientConfig.FocusCameraMode.CINEMATIC;
    }

    private static StationBehavior behaviorFor(StationBlockEntity station) {
        if (station instanceof SpinningWheelBlockEntity) return new WheelBehavior();
        if (station instanceof WeaversLoomBlockEntity) return new LoomBehavior();
        if (station instanceof WashTubBlockEntity) return new TubBehavior();
        if (station instanceof DryingRackBlockEntity) return new RackBehavior();
        return new WheelBehavior();
    }
}
