package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.station.LoomGeometry;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Interactive Weaver's Loom focus controller:
 * pattern book selection, spool seating, warp dressing, shed opening,
 * continuous shuttle sliding with gap recovery, accent swap, beater packing,
 * Repeat assist, and finished cloth beam roll-up.
 */
public final class LoomBehavior implements StationBehavior {
    private static LoomBehavior activeInstance;

    private final LoomPatternBook book = new LoomPatternBook();
    private final Gesture gesture = new Gesture();
    private float previewShuttleNorm;
    private float previewBeaterPull;
    private long lastMoveSendTick = -10;

    public static LoomBehavior currentIfStation(BlockPos pos) {
        if (activeInstance != null && StationFocus.isActive() && pos.equals(StationFocus.focusedPos())) {
            return activeInstance;
        }
        return null;
    }

    @Override
    public void onEnter(StationBlockEntity station) {
        activeInstance = this;
        book.close();
        gesture.end();
        if (station instanceof WeaversLoomBlockEntity loom) {
            previewShuttleNorm = loom.hlShuttleNorm();
            previewBeaterPull = loom.hlBeaterNorm();
        }
    }

    @Override
    public void onExit(StationBlockEntity station) {
        if (activeInstance == this) activeInstance = null;
        book.close();
        gesture.end();
        if (station instanceof WeaversLoomBlockEntity loom && loom.hlRepeatActive()) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_TOGGLE_REPEAT, 0);
        }
    }

    @Override
    public String shotKey(StationBlockEntity station) {
        return "loom";
    }

    public boolean isBookOpen() {
        return book.isOpen();
    }

    public boolean isDraggingShuttle() {
        return gesture.active() && "shuttle".equals(gesture.zone());
    }

    public boolean isPullingBeater() {
        return gesture.active() && "beater".equals(gesture.zone());
    }

    public float previewShuttleNorm() {
        return previewShuttleNorm;
    }

    public float previewBeaterPull() {
        return previewBeaterPull;
    }

    @Override
    public void tick(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor) {
        if (!(station instanceof WeaversLoomBlockEntity loom)) return;
        if (!isDraggingShuttle()) previewShuttleNorm = loom.hlShuttleNorm();
        if (!isPullingBeater()) previewBeaterPull = loom.hlBeaterNorm();
        if (!book.isOpen()) {
            updateHover(loom, ray, cursor);
        } else {
            cursor.setHover("", null);
        }
    }

    @Override
    public void onPointerMove(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my) {
        if (station instanceof WeaversLoomBlockEntity loom && !book.isOpen()) {
            updateHover(loom, ray, cursor);
        }
    }

    @Override
    public boolean onMouseDown(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my, int btn) {
        if (!(station instanceof WeaversLoomBlockEntity loom)) return false;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 427;
        int sh = mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 240;

        if (book.isOpen()) {
            return book.onMouseDown(loom, sw, sh, mx, my, btn);
        }
        if (btn != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        String zone = hitZone(loom, ray);
        if ("book".equals(zone)) {
            book.toggle(loom);
            return true;
        }
        if ("collect".equals(zone) || (!loom.hlActive() && loom.hasReadyOutputs())) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.COLLECT_READY);
            return true;
        }
        if (!loom.hlActive()) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_PLACE_SPOOL, 0);
            return true;
        }

        int stage = loom.hlStage();
        if (stage == HandsOnWeaving.STAGE_SEAT_SPOOLS) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_PLACE_SPOOL, 0);
            return true;
        }
        if (stage == HandsOnWeaving.STAGE_DRESS_WARP) {
            gesture.begin("dress", Vec3.ZERO, mx, my);
            return true;
        }
        if (stage == HandsOnWeaving.STAGE_ROLL_UP) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_ROLL_CLOTH);
            return true;
        }
        if (stage == HandsOnWeaving.STAGE_WEAVING) {
            if ("accent".equals(zone)) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_PICKUP_SHUTTLE);
                return true;
            }
            if ("heddle".equals(zone)) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_TOGGLE_SHED);
                return true;
            }
            if ("beater".equals(zone)) {
                previewBeaterPull = 0.25f;
                gesture.begin("beater", new Vec3(0, 0, LoomGeometry.BEATER_BACK_Z), mx, my);
                return true;
            }
            if ("shuttle".equals(zone) || "shuttle_left".equals(zone) || "shuttle_right".equals(zone)) {
                previewShuttleNorm = projectShuttleX(loom, ray, loom.hlShuttleNorm());
                gesture.begin("shuttle", new Vec3(previewShuttleNorm, 0, 0), mx, my);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onMouseDrag(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                               double mx, double my, int btn, double dx, double dy) {
        if (!(station instanceof WeaversLoomBlockEntity loom) || book.isOpen() || !gesture.active()) return false;

        if ("dress".equals(gesture.zone()) && loom.hlStage() == HandsOnWeaving.STAGE_DRESS_WARP) {
            gesture.move(new Vec3(mx, my, 0), mx, my);
            if (Math.abs(dy) >= 2.0 || gesture.accumulatedTravel() >= 14.0) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, "");
                gesture.end();
            }
            return true;
        }

        if ("shuttle".equals(gesture.zone()) && loom.hlStage() == HandsOnWeaving.STAGE_WEAVING) {
            float next = projectShuttleX(loom, ray, previewShuttleNorm);
            if (Math.abs(next - previewShuttleNorm) < 0.005f) {
                // Reverse X direction when looking straight into north front (-Z: left on screen = +X)
                next = clamp01(previewShuttleNorm - (float) (dx * 0.0045));
            }
            previewShuttleNorm = next;
            long now = clientTick();
            if (now - lastMoveSendTick >= 2) {
                lastMoveSendTick = now;
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE,
                        0, next, 0f, 0f, 0f, "");
            }
            return true;
        }

        if ("beater".equals(gesture.zone()) && loom.hlStage() == HandsOnWeaving.STAGE_WEAVING) {
            previewBeaterPull = clamp01(previewBeaterPull + (float) Math.max(0.0, dy * 0.014));
            if (previewBeaterPull >= 0.85f) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_BEATER_PULL,
                        0, 1.0f, 0f, 0f, 0f, "");
                previewBeaterPull = 0f;
                gesture.end();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseUp(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                             double mx, double my, int btn) {
        if (!(station instanceof WeaversLoomBlockEntity loom) || !gesture.active()) return false;
        String z = gesture.zone();
        gesture.end();

        if ("dress".equals(z)) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, "");
            return true;
        }
        if ("shuttle".equals(z)) {
            if (Math.abs(previewShuttleNorm - loom.hlShuttleNorm()) < 0.05f && !loom.hlHasLooseWeft()) {
                // Simple single click on shuttle channel sends it cleanly across
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE, 1);
            } else {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE,
                        0, previewShuttleNorm, 1f, 0f, 0f, "");
            }
            return true;
        }
        if ("beater".equals(z)) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_BEATER_PULL,
                    0, Math.max(0.9f, previewBeaterPull), 0f, 0f, 0f, "");
            previewBeaterPull = 0f;
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseScroll(StationBlockEntity station, PointerRay.Ray ray, double delta) {
        if (station instanceof WeaversLoomBlockEntity loom && book.isOpen()) {
            return book.onScroll(loom, delta);
        }
        return false;
    }

    @Override
    public boolean onKeyPress(StationBlockEntity station, int keyCode, int scanCode) {
        if (!(station instanceof WeaversLoomBlockEntity loom)) return false;

        if (book.isOpen()) {
            return book.onKeyPress(loom, keyCode, scanCode);
        }

        if (FocusKeys.matches(FocusKeys.BOOK, keyCode, scanCode)) {
            book.toggle(loom);
            return true;
        }

        int stage = loom.hlActive() ? loom.hlStage() : -1;

        if (FocusKeys.matches(FocusKeys.PRIMARY, keyCode, scanCode)) {
            if (!loom.hlActive()) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(),
                        loom.hasReadyOutputs() ? WorkAction.COLLECT_READY : WorkAction.LOOM_PLACE_SPOOL, 0);
                return true;
            }
            switch (stage) {
                case HandsOnWeaving.STAGE_SEAT_SPOOLS ->
                        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_PLACE_SPOOL, 0);
                case HandsOnWeaving.STAGE_DRESS_WARP ->
                        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, "");
                case HandsOnWeaving.STAGE_WEAVING -> {
                    if (!loom.hlShedOpen() && !loom.hlHasLooseWeft()) {
                        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_TOGGLE_SHED);
                    } else if (!loom.hlHasLooseWeft() || loom.hlShortGap()) {
                        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE, 1);
                    } else {
                        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_BEATER_PULL, 0, 1.0f, 0f, 0f, 0f, "");
                    }
                }
                case HandsOnWeaving.STAGE_ROLL_UP ->
                        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_ROLL_CLOTH);
            }
            return true;
        }

        if (FocusKeys.matches(FocusKeys.OUT, keyCode, scanCode) && stage == HandsOnWeaving.STAGE_WEAVING) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_TOGGLE_SHED);
            return true;
        }
        if (FocusKeys.matches(FocusKeys.LEFT, keyCode, scanCode) && stage == HandsOnWeaving.STAGE_WEAVING) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE, 0, 1.0f, 1f, 0f, 0f, "");
            return true;
        }
        if (FocusKeys.matches(FocusKeys.RIGHT, keyCode, scanCode) && stage == HandsOnWeaving.STAGE_WEAVING) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE, 0, 0.0f, 1f, 0f, 0f, "");
            return true;
        }
        if ((FocusKeys.matches(FocusKeys.IN, keyCode, scanCode) || FocusKeys.matches(FocusKeys.SECONDARY, keyCode, scanCode))) {
            if (stage == HandsOnWeaving.STAGE_ROLL_UP) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_ROLL_CLOTH);
                return true;
            }
            if (stage == HandsOnWeaving.STAGE_WEAVING) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_BEATER_PULL, 0, 1.0f, 0f, 0f, 0f, "");
                return true;
            }
            if (!loom.hlActive() && loom.hasReadyOutputs()) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.COLLECT_READY);
                return true;
            }
        }
        if (FocusKeys.matches(FocusKeys.SWAP, keyCode, scanCode) && stage == HandsOnWeaving.STAGE_WEAVING) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_PICKUP_SHUTTLE);
            return true;
        }
        if (FocusKeys.matches(FocusKeys.REPEAT, keyCode, scanCode)
                && ClientConfig.getBoolean(ClientConfig.HOLD_TO_REPEAT_WEAVING, true)
                && stage == HandsOnWeaving.STAGE_WEAVING) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_TOGGLE_REPEAT, -1);
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyRelease(StationBlockEntity station, int keyCode, int scanCode) {
        if (station instanceof WeaversLoomBlockEntity loom
                && !book.isOpen()
                && FocusKeys.matches(FocusKeys.REPEAT, keyCode, scanCode)
                && ClientConfig.get(ClientConfig.HOLD_MODE, ClientConfig.HoldMode.HOLD) == ClientConfig.HoldMode.HOLD
                && loom.hlRepeatActive()) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_TOGGLE_REPEAT, 0);
            return true;
        }
        return false;
    }

    @Override
    public void renderOverlay(StationBlockEntity station, GuiGraphics gfx, int screenW, int screenH, float partialTick) {
        if (station instanceof WeaversLoomBlockEntity loom) {
            book.render(loom, gfx, screenW, screenH);
        }
    }

    @Override
    public Component activeHint(StationBlockEntity station) {
        if (!(station instanceof WeaversLoomBlockEntity loom)) return null;
        if (book.isOpen()) {
            return Component.translatable("immersive_wool.hint.loom.book_open");
        }
        if (!loom.hlActive()) {
            if (loom.hasReadyOutputs()) {
                return Component.translatable("immersive_wool.hint.loom.collect",
                        FocusKeys.PRIMARY.getTranslatedKeyMessage());
            }
            return Component.translatable("immersive_wool.hint.loom.place",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage(),
                    FocusKeys.BOOK.getTranslatedKeyMessage());
        }
        return switch (loom.hlStage()) {
            case HandsOnWeaving.STAGE_SEAT_SPOOLS -> Component.translatable("immersive_wool.hint.loom.seat_spools",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
            case HandsOnWeaving.STAGE_DRESS_WARP -> Component.translatable("immersive_wool.hint.loom.dress_warp",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
            case HandsOnWeaving.STAGE_WEAVING -> {
                if (loom.hlNeedsSwap()) {
                    yield Component.translatable("immersive_wool.hint.loom.swap_shuttle",
                            FocusKeys.SWAP.getTranslatedKeyMessage());
                }
                if (loom.hlShortGap()) {
                    yield Component.translatable("immersive_wool.hint.loom.short_gap",
                            FocusKeys.PRIMARY.getTranslatedKeyMessage());
                }
                if (!loom.hlShedOpen()) {
                    yield Component.translatable("immersive_wool.hint.loom.open_shed",
                            FocusKeys.OUT.getTranslatedKeyMessage());
                }
                if (!loom.hlHasLooseWeft()) {
                    yield Component.translatable("immersive_wool.hint.loom.pass_shuttle",
                            FocusKeys.PRIMARY.getTranslatedKeyMessage());
                }
                yield Component.translatable("immersive_wool.hint.loom.pack_beater",
                        FocusKeys.IN.getTranslatedKeyMessage());
            }
            case HandsOnWeaving.STAGE_ROLL_UP -> Component.translatable("immersive_wool.hint.loom.roll_cloth",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
            default -> Component.translatable("immersive_wool.hint.loom.collect",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
        };
    }

    @Override
    public WorkArmPose.PoseSpec currentHandPose(StationBlockEntity station) {
        if (!(station instanceof WeaversLoomBlockEntity loom) || !loom.hlActive()) {
            return WorkArmPose.PoseSpec.IDLE;
        }
        boolean left = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT;
        int flags = WorkArmPose.FLAG_ACTIVE | WorkArmPose.FLAG_TWO_HANDED | (left ? WorkArmPose.FLAG_LEFT_HANDED : 0);
        if (isPullingBeater() || loom.hlBeaterNorm() > 0.1f) {
            return new WorkArmPose.PoseSpec("loom_beater", flags, previewBeaterPull, 0f);
        }
        if (loom.hlStage() == HandsOnWeaving.STAGE_WEAVING) {
            return new WorkArmPose.PoseSpec("loom_shuttle", flags, previewShuttleNorm, loom.hlShedOpen() ? 1f : 0f);
        }
        return new WorkArmPose.PoseSpec("loom_shed", flags, loom.hlWarp() / 1000f, 0f);
    }

    private void updateHover(WeaversLoomBlockEntity loom, PointerRay.Ray ray, FocusCursor cursor) {
        String zone = hitZone(loom, ray);
        if (zone.isEmpty()) {
            cursor.setHover("", null);
        } else {
            cursor.setHover(zone, Component.translatable("immersive_wool.zone.loom." + zone));
        }
    }

    private String hitZone(WeaversLoomBlockEntity loom, PointerRay.Ray ray) {
        Direction facing = facingOf(loom);
        BlockPos pos = loom.getBlockPos();
        double assist = ClientConfig.getDouble(ClientConfig.TARGET_ASSIST_MARGIN, 1.0);

        if (hit(ray, pos, facing, LoomGeometry.BOOK_REST_HIT, assist)) return "book";
        if (!loom.hlActive()) {
            if (loom.hasReadyOutputs() && hit(ray, pos, facing, LoomGeometry.CLOTH_BEAM_HIT, assist)) return "collect";
            if (hit(ray, pos, facing, LoomGeometry.SPOOL_PEG_MAIN_HIT, assist)
                    || hit(ray, pos, facing, LoomGeometry.WARP_FIELD_HIT, assist)) return "place";
            return "";
        }

        int stage = loom.hlStage();
        if (stage == HandsOnWeaving.STAGE_SEAT_SPOOLS) {
            if (hit(ray, pos, facing, LoomGeometry.SPOOL_PEG_MAIN_HIT, assist)
                    || hit(ray, pos, facing, LoomGeometry.SPOOL_PEG_ACCENT_HIT, assist)) return "spools";
            return "";
        }
        if (stage == HandsOnWeaving.STAGE_DRESS_WARP) {
            if (hit(ray, pos, facing, LoomGeometry.WARP_FIELD_HIT, assist)
                    || hit(ray, pos, facing, LoomGeometry.BEATER_BAR_HIT, assist)) return "dress";
            return "";
        }
        if (stage == HandsOnWeaving.STAGE_ROLL_UP) {
            if (hit(ray, pos, facing, LoomGeometry.CLOTH_BEAM_HIT, assist)
                    || hit(ray, pos, facing, LoomGeometry.WARP_FIELD_HIT, assist)) return "roll";
            return "";
        }
        if (hit(ray, pos, facing, LoomGeometry.ACCENT_SHUTTLE_HIT, assist)) return "accent";
        if (hit(ray, pos, facing, LoomGeometry.HEDDLE_BAR_HIT, assist)) return "heddle";
        if (hit(ray, pos, facing, LoomGeometry.BEATER_BAR_HIT, assist)) return "beater";
        if (hit(ray, pos, facing, LoomGeometry.SHUTTLE_REST_LEFT_HIT, assist)) return "shuttle_left";
        if (hit(ray, pos, facing, LoomGeometry.SHUTTLE_REST_RIGHT_HIT, assist)) return "shuttle_right";
        if (hit(ray, pos, facing, LoomGeometry.SHED_CHANNEL_HIT, assist)) return "shuttle";
        return "";
    }

    private static float projectShuttleX(WeaversLoomBlockEntity loom, PointerRay.Ray ray, float fallback) {
        Vec3 pt = ray.hitLocalPlaneZ(loom.getBlockPos(), facingOf(loom), LoomGeometry.SHUTTLE_Z);
        if (pt == null) return fallback;
        return (float) LoomGeometry.shuttleProgressFromLocalX(pt.x);
    }

    private static boolean hit(PointerRay.Ray ray, BlockPos pos, Direction facing, AABB box, double assist) {
        return ray.hitLocalBox(pos, facing, PointerRay.expandBox(box, assist)) != null;
    }

    private static Direction facingOf(StationBlockEntity station) {
        var st = station.getBlockState();
        return st.hasProperty(StationBlock.FACING) ? st.getValue(StationBlock.FACING) : Direction.NORTH;
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static long clientTick() {
        var lvl = Minecraft.getInstance().level;
        return lvl != null ? lvl.getGameTime() : 0L;
    }
}
