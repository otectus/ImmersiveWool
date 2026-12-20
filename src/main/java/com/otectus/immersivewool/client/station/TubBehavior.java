package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.station.TubGeometry;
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
 * Interactive Wash Tub behavior:
 * fill water -> preview dye color & cost in rim cup before committing ->
 * submerge/dunk dark/clumping fleece -> lift onto drain rim & collect.
 */
public final class TubBehavior implements StationBehavior {
    private static TubBehavior activeInstance;

    private final Gesture gesture = new Gesture();
    private float previewSubmerge;
    private long lastDunkSendTick = -10;

    public static TubBehavior currentIfStation(BlockPos pos) {
        if (activeInstance != null && StationFocus.isActive() && pos.equals(StationFocus.focusedPos())) {
            return activeInstance;
        }
        return null;
    }

    @Override
    public void onEnter(StationBlockEntity station) {
        activeInstance = this;
        gesture.end();
        previewSubmerge = station instanceof WashTubBlockEntity tub ? tub.htSubmergeNorm() : 0f;
    }

    @Override
    public void onExit(StationBlockEntity station) {
        if (activeInstance == this) activeInstance = null;
        gesture.end();
        previewSubmerge = 0f;
    }

    @Override
    public String shotKey(StationBlockEntity station) {
        return "tub";
    }

    public boolean isPressing() {
        return gesture.active() && "bundle".equals(gesture.zone());
    }

    public float previewSubmerge() {
        return previewSubmerge;
    }

    @Override
    public void tick(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor) {
        if (!(station instanceof WashTubBlockEntity tub)) return;
        if (!isPressing()) previewSubmerge = tub.htSubmergeNorm();
        updateHover(tub, ray, cursor);
    }

    @Override
    public void onPointerMove(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my) {
        if (station instanceof WashTubBlockEntity tub) {
            updateHover(tub, ray, cursor);
        }
    }

    @Override
    public boolean onMouseDown(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my, int btn) {
        if (!(station instanceof WashTubBlockEntity tub)) return false;
        if (btn == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (tub.htDyeStaged() && tub.view() == null) {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_CLEAR_DYE);
                return true;
            }
            return false;
        }
        if (btn != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        String zone = hitZone(tub, ray);
        if ("dye_cup".equals(zone)) {
            ClientWork.send(tub.getBlockPos(), tub.instanceId(),
                    (tub.htDyeStaged() && tub.view() == null) ? WorkAction.TUB_CLEAR_DYE : WorkAction.TUB_STAGE_DYE);
            return true;
        }
        if ("drain_rim".equals(zone)) {
            if (tub.hasReadyOutputs() && tub.htDraining()) {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_TAKE_OUTPUT);
            } else {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_LIFT_DRAIN);
            }
            return true;
        }
        if (tub.clientWater() <= 0) {
            ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_FILL_WATER);
            return true;
        }
        if (tub.hasReadyOutputs()) {
            ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_TAKE_OUTPUT);
            return true;
        }
        if (tub.clientInput().isEmpty() && tub.view() == null) {
            ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_INSERT_WOOL);
            return true;
        }
        gesture.begin("bundle", new Vec3(0, 0, 0), mx, my);
        previewSubmerge = 0.65f;
        lastDunkSendTick = clientTick();
        ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, previewSubmerge, 0f, 0f, 0f, "");
        return true;
    }

    @Override
    public boolean onMouseDrag(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                               double mx, double my, int btn, double dx, double dy) {
        if (!(station instanceof WashTubBlockEntity tub) || !isPressing()) return false;
        previewSubmerge = Math.max(0.05f, Math.min(1.0f, previewSubmerge + (float) (dy * 0.015)));
        long now = clientTick();
        if (now - lastDunkSendTick >= 4) {
            lastDunkSendTick = now;
            ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, previewSubmerge, 0f, 0f, 0f, "");
        }
        return true;
    }

    @Override
    public boolean onMouseUp(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor,
                             double mx, double my, int btn) {
        if (!(station instanceof WashTubBlockEntity tub) || !isPressing()) {
            gesture.end();
            return false;
        }
        gesture.end();
        previewSubmerge = 0f;
        ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, 0.0f, 0f, 0f, 0f, "");
        return true;
    }

    @Override
    public boolean onKeyPress(StationBlockEntity station, int keyCode, int scanCode) {
        if (!(station instanceof WashTubBlockEntity tub)) return false;

        if (FocusKeys.matches(FocusKeys.PRIMARY, keyCode, scanCode)) {
            if (tub.clientWater() <= 0) {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_FILL_WATER);
            } else if (tub.hasReadyOutputs()) {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_TAKE_OUTPUT);
            } else if (tub.clientInput().isEmpty() && tub.view() == null) {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_INSERT_WOOL);
            } else {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, 0.85f, 0f, 0f, 0f, "");
            }
            return true;
        }
        if (FocusKeys.matches(FocusKeys.IN, keyCode, scanCode)) {
            ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, 0.90f, 0f, 0f, 0f, "");
            return true;
        }
        if (FocusKeys.matches(FocusKeys.OUT, keyCode, scanCode) || FocusKeys.matches(FocusKeys.SECONDARY, keyCode, scanCode)) {
            if (tub.hasReadyOutputs()) {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_TAKE_OUTPUT);
            } else {
                ClientWork.send(tub.getBlockPos(), tub.instanceId(), WorkAction.TUB_LIFT_DRAIN);
            }
            return true;
        }
        if (FocusKeys.matches(FocusKeys.SWAP, keyCode, scanCode)) {
            ClientWork.send(tub.getBlockPos(), tub.instanceId(),
                    (tub.htDyeStaged() && tub.view() == null) ? WorkAction.TUB_CLEAR_DYE : WorkAction.TUB_STAGE_DYE);
            return true;
        }
        return false;
    }

    @Override
    public Component activeHint(StationBlockEntity station) {
        if (!(station instanceof WashTubBlockEntity tub)) return null;
        if (tub.clientWater() <= 0) {
            return Component.translatable("immersive_wool.hint.tub.fill", FocusKeys.PRIMARY.getTranslatedKeyMessage());
        }
        if (tub.hasReadyOutputs()) {
            return Component.translatable("immersive_wool.hint.tub.collect", FocusKeys.PRIMARY.getTranslatedKeyMessage());
        }
        if (tub.clientInput().isEmpty() && tub.view() == null) {
            return Component.translatable("immersive_wool.hint.tub.place",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage(), FocusKeys.SWAP.getTranslatedKeyMessage());
        }
        if (tub.htDyeStaged() && tub.job() == null) {
            return Component.translatable("immersive_wool.hint.tub.preview",
                    tub.htPreviewCost(), FocusKeys.PRIMARY.getTranslatedKeyMessage(), FocusKeys.SWAP.getTranslatedKeyMessage());
        }
        return Component.translatable("immersive_wool.hint.tub.dunk",
                FocusKeys.PRIMARY.getTranslatedKeyMessage(), FocusKeys.SECONDARY.getTranslatedKeyMessage());
    }

    @Override
    public WorkArmPose.PoseSpec currentHandPose(StationBlockEntity station) {
        if (!(station instanceof WashTubBlockEntity tub)) return WorkArmPose.PoseSpec.IDLE;
        boolean left = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT;
        int flags = WorkArmPose.FLAG_ACTIVE | WorkArmPose.FLAG_TWO_HANDED | (left ? WorkArmPose.FLAG_LEFT_HANDED : 0);
        return new WorkArmPose.PoseSpec("tub_submerge", flags, previewSubmerge, 0f);
    }

    private void updateHover(WashTubBlockEntity tub, PointerRay.Ray ray, FocusCursor cursor) {
        String zone = hitZone(tub, ray);
        if (zone.isEmpty()) {
            cursor.setHover("", null);
        } else if ("dye_cup".equals(zone) && tub.htDyeStaged()) {
            cursor.setHover(zone, Component.translatable("immersive_wool.zone.tub.dye_cup_preview", tub.htPreviewCost()));
        } else {
            cursor.setHover(zone, Component.translatable("immersive_wool.zone.tub." + zone));
        }
    }

    private String hitZone(WashTubBlockEntity tub, PointerRay.Ray ray) {
        Direction facing = facingOf(tub);
        BlockPos pos = tub.getBlockPos();
        double assist = ClientConfig.getDouble(ClientConfig.TARGET_ASSIST_MARGIN, 1.0);
        if (hit(ray, pos, facing, TubGeometry.DYE_CUP_HIT, assist)) return "dye_cup";
        if (hit(ray, pos, facing, TubGeometry.DRAIN_RIM_HIT, assist)) return "drain_rim";
        if (hit(ray, pos, facing, TubGeometry.BUNDLE_HIT, assist)
                || hit(ray, pos, facing, TubGeometry.BASIN_HIT, assist)) return "bundle";
        return "";
    }

    private static boolean hit(PointerRay.Ray ray, BlockPos pos, Direction facing, AABB box, double assist) {
        return ray.hitLocalBox(pos, facing, PointerRay.expandBox(box, assist)) != null;
    }

    private static Direction facingOf(StationBlockEntity station) {
        var st = station.getBlockState();
        return st.hasProperty(StationBlock.FACING) ? st.getValue(StationBlock.FACING) : Direction.NORTH;
    }

    private static long clientTick() {
        var lvl = Minecraft.getInstance().level;
        return lvl != null ? lvl.getGameTime() : 0L;
    }
}
