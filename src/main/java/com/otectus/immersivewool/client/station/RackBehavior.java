package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.station.RackGeometry;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.AABB;

/**
 * Interactive Drying Rack focus behavior:
 * hover/select any of the 4 horizontal bars, hang wet fleece to dry passively,
 * watch weight & drips ease, or lift dry skeins off cleanly.
 */
public final class RackBehavior implements StationBehavior {
    private static RackBehavior activeInstance;

    private int selectedLane;

    public static RackBehavior currentIfStation(BlockPos pos) {
        if (activeInstance != null && StationFocus.isActive() && pos.equals(StationFocus.focusedPos())) {
            return activeInstance;
        }
        return null;
    }

    @Override
    public void onEnter(StationBlockEntity station) {
        activeInstance = this;
        selectedLane = 0;
    }

    @Override
    public void onExit(StationBlockEntity station) {
        if (activeInstance == this) activeInstance = null;
    }

    @Override
    public String shotKey(StationBlockEntity station) {
        return "rack";
    }

    public int selectedLane() {
        return selectedLane;
    }

    @Override
    public void tick(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor) {
        if (station instanceof DryingRackBlockEntity rack) {
            updateHover(rack, ray, cursor);
        }
    }

    @Override
    public void onPointerMove(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my) {
        if (station instanceof DryingRackBlockEntity rack) {
            updateHover(rack, ray, cursor);
        }
    }

    @Override
    public boolean onMouseDown(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my, int btn) {
        if (!(station instanceof DryingRackBlockEntity rack) || btn != 0) return false;
        int lane = hitLane(rack, ray);
        if (lane < 0) lane = selectedLane;
        selectedLane = lane;
        triggerLaneAction(rack, lane);
        return true;
    }

    @Override
    public boolean onMouseDrag(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my, int btn, double dx, double dy) {
        return false;
    }

    @Override
    public boolean onMouseUp(StationBlockEntity station, PointerRay.Ray ray, FocusCursor cursor, double mx, double my, int btn) {
        return false;
    }

    @Override
    public boolean onKeyPress(StationBlockEntity station, int keyCode, int scanCode) {
        if (!(station instanceof DryingRackBlockEntity rack)) return false;

        if (FocusKeys.matches(FocusKeys.OUT, keyCode, scanCode)) {
            selectedLane = Math.max(0, selectedLane - 1);
            return true;
        }
        if (FocusKeys.matches(FocusKeys.IN, keyCode, scanCode)) {
            selectedLane = Math.min(RackGeometry.LANE_COUNT - 1, selectedLane + 1);
            return true;
        }
        if (FocusKeys.matches(FocusKeys.PRIMARY, keyCode, scanCode)) {
            triggerLaneAction(rack, selectedLane);
            return true;
        }
        if (FocusKeys.matches(FocusKeys.SECONDARY, keyCode, scanCode)) {
            ClientWork.send(rack.getBlockPos(), rack.instanceId(), WorkAction.COLLECT_READY, -1);
            return true;
        }
        return false;
    }

    @Override
    public Component activeHint(StationBlockEntity station) {
        if (!(station instanceof DryingRackBlockEntity rack)) return null;
        var view = rack.view(selectedLane);
        if (view != null && view.state().name().equals("READY")) {
            return Component.translatable("immersive_wool.hint.rack.take",
                    FocusKeys.PRIMARY.getTranslatedKeyMessage());
        }
        if (view != null) {
            int pct = Math.round(view.progressPermille() / 10f);
            return Component.translatable("immersive_wool.hint.rack.drying",
                    selectedLane + 1, pct, FocusKeys.SECONDARY.getTranslatedKeyMessage());
        }
        return Component.translatable("immersive_wool.hint.rack.hang",
                selectedLane + 1, FocusKeys.PRIMARY.getTranslatedKeyMessage());
    }

    @Override
    public WorkArmPose.PoseSpec currentHandPose(StationBlockEntity station) {
        boolean left = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT;
        int flags = WorkArmPose.FLAG_ACTIVE | WorkArmPose.FLAG_TWO_HANDED | (left ? WorkArmPose.FLAG_LEFT_HANDED : 0);
        return new WorkArmPose.PoseSpec("rack_hang", flags, selectedLane / 3f, 0f);
    }

    private void triggerLaneAction(DryingRackBlockEntity rack, int lane) {
        var view = rack.view(lane);
        var contents = rack.clientLane(lane);
        if (view != null && view.state().name().equals("READY")) {
            ClientWork.send(rack.getBlockPos(), rack.instanceId(), WorkAction.RACK_TAKE_LANE, lane);
        } else if (view == null && !contents.isEmpty()) {
            if (contents.getItem() instanceof com.otectus.immersivewool.item.MaterialItem m
                    && m.stage() == com.otectus.immersivewool.material.Stage.WET) {
                ClientWork.send(rack.getBlockPos(), rack.instanceId(), WorkAction.RACK_HANG_LANE, lane);
            } else {
                ClientWork.send(rack.getBlockPos(), rack.instanceId(), WorkAction.RACK_TAKE_LANE, lane);
            }
        } else if (view == null) {
            ClientWork.send(rack.getBlockPos(), rack.instanceId(), WorkAction.RACK_HANG_LANE, lane);
        } else {
            ClientWork.send(rack.getBlockPos(), rack.instanceId(), WorkAction.RACK_TAKE_LANE, -1);
        }
    }

    private void updateHover(DryingRackBlockEntity rack, PointerRay.Ray ray, FocusCursor cursor) {
        int lane = hitLane(rack, ray);
        if (lane >= 0) {
            selectedLane = lane;
            cursor.setHover("lane_" + lane, Component.translatable("immersive_wool.zone.rack.lane", lane + 1));
        } else {
            cursor.setHover("", null);
        }
    }

    private int hitLane(DryingRackBlockEntity rack, PointerRay.Ray ray) {
        var st = rack.getBlockState();
        Direction facing = st.hasProperty(StationBlock.FACING) ? st.getValue(StationBlock.FACING) : Direction.NORTH;
        BlockPos pos = rack.getBlockPos();
        double assist = ClientConfig.getDouble(ClientConfig.TARGET_ASSIST_MARGIN, 1.0);
        for (int lane = 0; lane < RackGeometry.LANE_COUNT; lane++) {
            AABB box = PointerRay.expandBox(RackGeometry.LANE_HITS[lane], assist);
            if (ray.hitLocalBox(pos, facing, box) != null) return lane;
        }
        return -1;
    }
}
