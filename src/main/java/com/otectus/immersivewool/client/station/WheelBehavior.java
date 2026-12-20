package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.minigame.HandsOnSpinning;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.station.StationFrame;
import com.otectus.immersivewool.station.WheelGeometry;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Hands-on Spinning Wheel interactive behavior:
 * overhead carding strokes -> rolag roll onto distaff -> 3/4 off-shoulder spinning
 * with rim momentum pushes and spatial drafting draw/feed control.
 */
public final class WheelBehavior implements StationBehavior {
    private static WheelBehavior activeInstance;

    private final Gesture gesture = new Gesture();
    private boolean mouseHoldingDraw;
    private boolean kbHoldingDraw;
    private float desiredDrawNorm = 0.48f;
    private int cardStepIndex;
    private long lastStrokeSendTick = -10;
    private long lastDrawSendTick = -10;
    private long lastSoundTick = -10;
    private Vec3 localCardCursor = new Vec3(0.5, WheelGeometry.BENCH_TOP_Y + 0.03, 0.5);

    public static WheelBehavior currentIfStation(BlockPos pos) {
        if (activeInstance != null && StationFocus.isActive() && pos.equals(StationFocus.focusedPos())) {
            return activeInstance;
        }
        return null;
    }

    @Override
    public void onEnter(StationBlockEntity station) {
        activeInstance = this;
        gesture.end();
        mouseHoldingDraw = false;
        kbHoldingDraw = false;
        if (station instanceof SpinningWheelBlockEntity wheel && wheel.hsActive()) {
            desiredDrawNorm = Math.max(0.20f, Math.min(0.80f, wheel.hsDrawNorm()));
        } else {
            desiredDrawNorm = 0.48f;
        }
    }

    @Override
    public void onExit(StationBlockEntity station) {
        if (activeInstance == this) {
            activeInstance = null;
        }
        if (station != null) {
            WorkSounds.stopWheelLoop(station.getBlockPos());
        }
        if ((mouseHoldingDraw || kbHoldingDraw) && station != null) {
            ClientWork.send(station.getBlockPos(), station.instanceId(), WorkAction.WHEEL_DRAW_STEP,
                    1, desiredDrawNorm, 0f, 0f, 0f, "");
        }
        mouseHoldingDraw = false;
        kbHoldingDraw = false;
        gesture.end();
    }

    @Override
    public String shotKey(StationBlockEntity station) {
        if (station instanceof SpinningWheelBlockEntity wheel
                && wheel.hsActive()
                && wheel.hsStage() >= HandsOnSpinning.STAGE_CATCH_LEADER) {
            return "wheel_spin";
        }
        return "wheel_card";
    }

    public boolean isDraftingHeld() {
        return mouseHoldingDraw || kbHoldingDraw;
    }

    public float desiredDrawNorm() {
        return desiredDrawNorm;
    }

    public Vec3 localCardCursor() {
        return localCardCursor;
    }

    public boolean isCardStroking() {
        return gesture.active() && "card".equals(gesture.zone());
    }

    @Override
    public void tick(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor) {
        if (!(station instanceof SpinningWheelBlockEntity wheel)) return;
        updateHover(wheel, ray, cursor);

        boolean activeSpinSound = wheel.hsActive() && wheel.hsStage() >= HandsOnSpinning.STAGE_CATCH_LEADER && wheel.hsSpeed() > 15;
        WorkSounds.updateWheelLoop(wheel.getBlockPos(), wheel.hsSpeed() / 750f, activeSpinSound);

        boolean holding = isDraftingHeld();
        if (holding && wheel.hsActive() && wheel.hsStage() == HandsOnSpinning.STAGE_SPINNING) {
            float drawDelta = 0f;
            if (isKeyDown(FocusKeys.OUT) || isKeyDown(FocusKeys.RIGHT)) drawDelta += 0.032f;
            if (isKeyDown(FocusKeys.IN) || isKeyDown(FocusKeys.LEFT)) drawDelta -= 0.032f;
            desiredDrawNorm = Math.max(0.02f, Math.min(0.98f, desiredDrawNorm + drawDelta));
        }

        long now = clientTick();
        if (wheel.hsActive() && wheel.hsStage() == HandsOnSpinning.STAGE_SPINNING
                && (holding || (lastDrawSendTick >= 0 && now - lastDrawSendTick <= 4 && wheel.hsSpeed() > 0))) {
            if (now - lastDrawSendTick >= 2) {
                lastDrawSendTick = now;
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_DRAW_STEP,
                        2, desiredDrawNorm, holding ? 1f : 0f, 0f, 0f, "");
            }
        }
    }

    @Override
    public void onPointerMove(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my) {
        if (station instanceof SpinningWheelBlockEntity wheel) {
            updateHover(wheel, ray, cursor);
        }
    }

    @Override
    public boolean onMouseDown(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                               double mx, double my, int button) {
        if (!(station instanceof SpinningWheelBlockEntity wheel)) return false;

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (wheel.hsActive() && wheel.hsStage() >= HandsOnSpinning.STAGE_CATCH_LEADER) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_PUSH_RIM, 360);
                return true;
            }
            return false;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        String zone = hitZone(wheel, ray);
        if (!wheel.hsActive()) {
            if ("collect".equals(zone) || wheel.hasReadyOutputs()) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.COLLECT_READY);
            } else if ("carders".equals(zone)) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_TOGGLE_CARDERS);
            } else {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_PLACE_RAW);
            }
            return true;
        }

        int stage = wheel.hsStage();
        if (stage == HandsOnSpinning.STAGE_CARDING) {
            if ("carders".equals(zone)) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_TOGGLE_CARDERS);
                return true;
            }
            Vec3 padPt = projectToPad(wheel, ray);
            gesture.begin("card", padPt, mx, my);
            localCardCursor = padPt;
            return true;
        }
        if (stage == HandsOnSpinning.STAGE_ROLAG_READY) {
            ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_ROLL_ROLAG);
            return true;
        }
        if (stage == HandsOnSpinning.STAGE_CATCH_LEADER) {
            if ("rim".equals(zone)) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_PUSH_RIM, 380);
            } else {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_CATCH_LEADER);
            }
            return true;
        }
        if (stage == HandsOnSpinning.STAGE_SPINNING) {
            if (wheel.hsSlipped()) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_REJOIN_END);
                return true;
            }
            if ("rim".equals(zone)) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_PUSH_RIM, 380);
                gesture.begin("rim", Vec3.ZERO, mx, my);
                return true;
            }
            if (ClientConfig.get(ClientConfig.HOLD_MODE, ClientConfig.HoldMode.HOLD) == ClientConfig.HoldMode.TOGGLE) {
                mouseHoldingDraw = !mouseHoldingDraw;
            } else {
                mouseHoldingDraw = true;
            }
            desiredDrawNorm = computeDrawFromRay(wheel, ray, desiredDrawNorm);
            gesture.begin("draw", new Vec3(desiredDrawNorm, 0, 0), mx, my);
            sendDrawNow(wheel, true);
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseDrag(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                               double mx, double my, int button, double dx, double dy) {
        if (!(station instanceof SpinningWheelBlockEntity wheel) || !gesture.active()) return false;

        if ("card".equals(gesture.zone()) && wheel.hsStage() == HandsOnSpinning.STAGE_CARDING) {
            Vec3 prev = gesture.lastLocal();
            Vec3 next = projectToPad(wheel, ray);
            double dist = next.distanceTo(prev);
            if (dist < 0.008) {
                // Fallback if ray angle barely moves horizontally
                next = new Vec3(
                        clamp(prev.x + dx * 0.0035, 0.20, 0.86),
                        WheelGeometry.BENCH_TOP_Y + 0.03,
                        clamp(prev.z + dy * 0.0035, 0.22, 0.80)
                );
                dist = next.distanceTo(prev);
            }
            localCardCursor = next;
            long now = clientTick();
            if (dist >= 0.04 && now - lastStrokeSendTick >= 2) {
                lastStrokeSendTick = now;
                float vx = (float) clamp((next.x - prev.x) * 4.0, -1.8, 1.8);
                float vz = (float) clamp((next.z - prev.z) * 4.0, -1.8, 1.8);
                gesture.move(next, mx, my);
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_CARD_STROKE,
                        0, (float) next.x, (float) next.z, vx, vz, "");
                if (now - lastSoundTick >= 5) {
                    lastSoundTick = now;
                    WorkSounds.playAt(wheel.getBlockPos(), ModSounds.CARDER_RASP.get(), 0.42f,
                            0.95f + Math.min(0.3f, (float) dist * 0.8f));
                }
            }
            return true;
        }

        if ("draw".equals(gesture.zone()) && wheel.hsStage() == HandsOnSpinning.STAGE_SPINNING) {
            float nextDraw = computeDrawFromRay(wheel, ray, desiredDrawNorm);
            if (Math.abs(nextDraw - desiredDrawNorm) < 0.003f) {
                nextDraw = (float) clamp(desiredDrawNorm - dy * 0.004 + dx * 0.004, 0.02, 0.98);
            }
            desiredDrawNorm = nextDraw;
            gesture.move(new Vec3(nextDraw, 0, 0), mx, my);
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseUp(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                             double mx, double my, int button) {
        if (!(station instanceof SpinningWheelBlockEntity wheel)) {
            gesture.end();
            return false;
        }
        boolean wasDraw = "draw".equals(gesture.zone());
        gesture.end();
        if (wasDraw && ClientConfig.get(ClientConfig.HOLD_MODE, ClientConfig.HoldMode.HOLD) == ClientConfig.HoldMode.HOLD) {
            mouseHoldingDraw = false;
            sendDrawNow(wheel, kbHoldingDraw);
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseScroll(StationBlockEntity station, PointerRay.Ray ray, double delta) {
        if (!(station instanceof SpinningWheelBlockEntity wheel) || !wheel.hsActive()) return false;
        if (wheel.hsStage() == HandsOnSpinning.STAGE_SPINNING) {
            desiredDrawNorm = (float) clamp(desiredDrawNorm + delta * 0.06, 0.02, 0.98);
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyPress(StationBlockEntity station, int keyCode, int scanCode) {
        if (!(station instanceof SpinningWheelBlockEntity wheel)) return false;
        int stage = wheel.hsActive() ? wheel.hsStage() : -1;

        if (FocusKeys.matches(FocusKeys.PRIMARY, keyCode, scanCode)) {
            if (!wheel.hsActive()) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(),
                        wheel.hasReadyOutputs() ? WorkAction.COLLECT_READY : WorkAction.WHEEL_PLACE_RAW);
                return true;
            }
            switch (stage) {
                case HandsOnSpinning.STAGE_CARDING -> {
                    int row = (cardStepIndex / 2) % 3;
                    int col = (cardStepIndex % 2) == 0 ? 1 : 2;
                    Vec3 pos = WheelGeometry.clumpLocalPos(row, col);
                    float vx = (cardStepIndex % 2 == 0) ? 0.65f : -0.65f;
                    cardStepIndex++;
                    localCardCursor = pos;
                    ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_CARD_STROKE,
                            0, (float) pos.x, (float) pos.z, vx, 0.15f, "");
                    WorkSounds.playAt(wheel.getBlockPos(), ModSounds.CARDER_RASP.get(), 0.45f, 1.0f);
                }
                case HandsOnSpinning.STAGE_ROLAG_READY ->
                        ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_ROLL_ROLAG);
                case HandsOnSpinning.STAGE_CATCH_LEADER ->
                        ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_CATCH_LEADER);
                case HandsOnSpinning.STAGE_SPINNING -> {
                    if (wheel.hsSlipped()) {
                        ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_REJOIN_END);
                    } else {
                        ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_PUSH_RIM, 380);
                    }
                }
            }
            return true;
        }

        if (FocusKeys.matches(FocusKeys.SECONDARY, keyCode, scanCode)) {
            if (stage == HandsOnSpinning.STAGE_ROLAG_READY) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_ROLL_ROLAG);
                return true;
            }
            if (stage == HandsOnSpinning.STAGE_CARDING) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_TOGGLE_CARDERS);
                return true;
            }
            if (!wheel.hsActive() && wheel.hasReadyOutputs()) {
                ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.COLLECT_READY);
                return true;
            }
        }

        if (FocusKeys.matches(FocusKeys.SWAP, keyCode, scanCode)) {
            ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_TOGGLE_CARDERS);
            return true;
        }

        if (FocusKeys.matches(FocusKeys.REPEAT, keyCode, scanCode) && stage == HandsOnSpinning.STAGE_SPINNING) {
            kbHoldingDraw = !kbHoldingDraw;
            sendDrawNow(wheel, isDraftingHeld());
            return true;
        }

        if (stage == HandsOnSpinning.STAGE_SPINNING && (FocusKeys.matches(FocusKeys.OUT, keyCode, scanCode)
                || FocusKeys.matches(FocusKeys.IN, keyCode, scanCode)
                || FocusKeys.matches(FocusKeys.LEFT, keyCode, scanCode)
                || FocusKeys.matches(FocusKeys.RIGHT, keyCode, scanCode))) {
            kbHoldingDraw = true;
            sendDrawNow(wheel, true);
            return true;
        }

        return false;
    }

    @Override
    public boolean onKeyRelease(StationBlockEntity station, int keyCode, int scanCode) {
        if (!(station instanceof SpinningWheelBlockEntity wheel)) return false;
        if (ClientConfig.get(ClientConfig.HOLD_MODE, ClientConfig.HoldMode.HOLD) == ClientConfig.HoldMode.HOLD
                && (FocusKeys.matches(FocusKeys.OUT, keyCode, scanCode)
                || FocusKeys.matches(FocusKeys.IN, keyCode, scanCode)
                || FocusKeys.matches(FocusKeys.LEFT, keyCode, scanCode)
                || FocusKeys.matches(FocusKeys.RIGHT, keyCode, scanCode))) {
            if (!isKeyDown(FocusKeys.OUT) && !isKeyDown(FocusKeys.IN)
                    && !isKeyDown(FocusKeys.LEFT) && !isKeyDown(FocusKeys.RIGHT)) {
                kbHoldingDraw = false;
                sendDrawNow(wheel, mouseHoldingDraw);
                return true;
            }
        }
        return false;
    }

    @Override
    public Component activeHint(StationBlockEntity station) {
        if (!(station instanceof SpinningWheelBlockEntity wheel)) return null;
        if (!wheel.hsActive()) {
            if (wheel.hasReadyOutputs()) {
                return Component.translatable("immersive_wool.hint.wheel.collect",
                        FocusKeys.PRIMARY.getTranslatedKeyMessage());
            }
            return Component.translatable("immersive_wool.hint.wheel.place",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
        }
        return switch (wheel.hsStage()) {
            case HandsOnSpinning.STAGE_CARDING -> Component.translatable("immersive_wool.hint.wheel.card",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
            case HandsOnSpinning.STAGE_ROLAG_READY -> Component.translatable("immersive_wool.hint.wheel.roll",
                    FocusKeys.SECONDARY.getTranslatedKeyMessage());
            case HandsOnSpinning.STAGE_CATCH_LEADER -> Component.translatable("immersive_wool.hint.wheel.catch",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
            case HandsOnSpinning.STAGE_SPINNING -> {
                if (wheel.hsSlipped()) {
                    yield Component.translatable("immersive_wool.hint.wheel.rejoin",
                            FocusKeys.PRIMARY.getTranslatedKeyMessage());
                }
                if (wheel.hsSpeed() < 160) {
                    yield Component.translatable("immersive_wool.hint.wheel.push_rim",
                            FocusKeys.PRIMARY.getTranslatedKeyMessage());
                }
                if (wheel.hsSlack() > 350) {
                    yield Component.translatable("immersive_wool.hint.wheel.ease_slack");
                }
                if (wheel.hsStrain() > 620) {
                    yield Component.translatable("immersive_wool.hint.wheel.ease_strain");
                }
                yield Component.translatable("immersive_wool.hint.wheel.spin",
                        FocusKeys.PRIMARY.getTranslatedKeyMessage(),
                        FocusKeys.OUT.getTranslatedKeyMessage(),
                        FocusKeys.IN.getTranslatedKeyMessage());
            }
            default -> Component.translatable("immersive_wool.hint.wheel.collect",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
        };
    }

    @Override
    public WorkArmPose.PoseSpec currentHandPose(StationBlockEntity station) {
        if (!(station instanceof SpinningWheelBlockEntity wheel) || !wheel.hsActive()) {
            return WorkArmPose.PoseSpec.IDLE;
        }
        boolean left = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT;
        int flags = WorkArmPose.FLAG_ACTIVE | WorkArmPose.FLAG_TWO_HANDED | (left ? WorkArmPose.FLAG_LEFT_HANDED : 0);
        if (wheel.hsStage() == HandsOnSpinning.STAGE_CARDING || wheel.hsStage() == HandsOnSpinning.STAGE_ROLAG_READY) {
            return new WorkArmPose.PoseSpec("card", flags, (float) localCardCursor.x, (float) localCardCursor.z);
        }
        if ("rim".equals(gesture.zone())) {
            return new WorkArmPose.PoseSpec("spin_wheel", flags, (wheel.hsAngleTenthDeg() % 3600) / 3600f, 0f);
        }
        return new WorkArmPose.PoseSpec("spin_draw", flags, desiredDrawNorm, wheel.hsSpeed() / 1000f);
    }

    private void sendDrawNow(SpinningWheelBlockEntity wheel, boolean holding) {
        lastDrawSendTick = clientTick();
        ClientWork.send(wheel.getBlockPos(), wheel.instanceId(), WorkAction.WHEEL_DRAW_STEP,
                1, desiredDrawNorm, holding ? 1f : 0f, 0f, 0f, "");
    }

    private void updateHover(SpinningWheelBlockEntity wheel, PointerRay.Ray ray, FocusCursor cursor) {
        String zone = hitZone(wheel, ray);
        if (zone.isEmpty()) {
            cursor.setHover("", null);
            return;
        }
        cursor.setHover(zone, Component.translatable("immersive_wool.zone.wheel." + zone));
    }

    private String hitZone(SpinningWheelBlockEntity wheel, PointerRay.Ray ray) {
        Direction facing = facingOf(wheel);
        BlockPos pos = wheel.getBlockPos();
        double assist = ClientConfig.getDouble(ClientConfig.TARGET_ASSIST_MARGIN, 1.0);

        if (!wheel.hsActive()) {
            if (wheel.hasReadyOutputs() && hit(ray, pos, facing, WheelGeometry.BOBBIN_HIT, assist)) return "collect";
            if (hit(ray, pos, facing, WheelGeometry.CARDER_REST_HIT, assist)) return "carders";
            if (hit(ray, pos, facing, WheelGeometry.CARDING_PAD_HIT, assist)) return "place";
            return "";
        }

        int stage = wheel.hsStage();
        if (stage == HandsOnSpinning.STAGE_CARDING) {
            if (hit(ray, pos, facing, WheelGeometry.CARDER_REST_HIT, assist)) return "carders";
            if (hit(ray, pos, facing, WheelGeometry.CARDING_PAD_HIT, assist)) return "card";
            return "";
        }
        if (stage == HandsOnSpinning.STAGE_ROLAG_READY) {
            if (hit(ray, pos, facing, WheelGeometry.ROLAG_ROLL_HIT, assist)
                    || hit(ray, pos, facing, WheelGeometry.CARDING_PAD_HIT, assist)
                    || hit(ray, pos, facing, WheelGeometry.DISTAFF_HIT, assist)) {
                return "roll";
            }
            return "";
        }
        if (stage == HandsOnSpinning.STAGE_CATCH_LEADER) {
            if (hit(ray, pos, facing, WheelGeometry.WHEEL_RIM_HIT, assist)
                    || hit(ray, pos, facing, WheelGeometry.TREADLE_HIT, assist)) return "rim";
            if (hit(ray, pos, facing, WheelGeometry.BOBBIN_HIT, assist)
                    || hit(ray, pos, facing, WheelGeometry.DISTAFF_HIT, assist)) return "catch";
            return "";
        }
        if (stage == HandsOnSpinning.STAGE_SPINNING) {
            if (wheel.hsSlipped()) {
                if (hit(ray, pos, facing, WheelGeometry.BOBBIN_HIT, assist * 1.2)
                        || hit(ray, pos, facing, WheelGeometry.DRAW_CORRIDOR_HIT, assist)) return "rejoin";
            }
            if (hit(ray, pos, facing, WheelGeometry.WHEEL_RIM_HIT, assist)
                    || hit(ray, pos, facing, WheelGeometry.TREADLE_HIT, assist)) return "rim";
            if (hit(ray, pos, facing, WheelGeometry.DRAW_CORRIDOR_HIT, assist)
                    || hit(ray, pos, facing, WheelGeometry.BOBBIN_HIT, assist)) return "draw";
        }
        return "";
    }

    private static boolean hit(PointerRay.Ray ray, BlockPos pos, Direction facing, AABB box, double assist) {
        return ray.hitLocalBox(pos, facing, PointerRay.expandBox(box, assist)) != null;
    }

    private static Vec3 projectToPad(SpinningWheelBlockEntity wheel, PointerRay.Ray ray) {
        Vec3 pt = ray.hitLocalPlaneY(wheel.getBlockPos(), facingOf(wheel), WheelGeometry.BENCH_TOP_Y + 0.03);
        if (pt == null) return new Vec3(0.5, WheelGeometry.BENCH_TOP_Y + 0.03, 0.5);
        return new Vec3(clamp(pt.x, 0.22, 0.86), WheelGeometry.BENCH_TOP_Y + 0.03, clamp(pt.z, 0.24, 0.80));
    }

    private static float computeDrawFromRay(SpinningWheelBlockEntity wheel, PointerRay.Ray ray, float fallback) {
        Vec3 pt = ray.hitLocalPlaneY(wheel.getBlockPos(), facingOf(wheel), WheelGeometry.DRAW_PLANE_Y);
        if (pt == null) return fallback;
        double d = WheelGeometry.computeDrawNormalized(pt);
        return (float) clamp(d, 0.02, 0.98);
    }

    private static Direction facingOf(StationBlockEntity station) {
        var st = station.getBlockState();
        return st.hasProperty(StationBlock.FACING) ? st.getValue(StationBlock.FACING) : Direction.NORTH;
    }

    private static boolean isKeyDown(net.minecraft.client.KeyMapping key) {
        var win = Minecraft.getInstance().getWindow();
        if (win == null) return false;
        var input = key.getKey();
        if (input.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM) {
            return com.mojang.blaze3d.platform.InputConstants.isKeyDown(win.getWindow(), input.getValue());
        }
        return false;
    }

    private static long clientTick() {
        var lvl = Minecraft.getInstance().level;
        return lvl != null ? lvl.getGameTime() : 0L;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
