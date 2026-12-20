package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.client.StationNotices;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Single-action input router inside StationFocus.
 * Maps pointer movement, drag strokes, scroll wheel, and rebindable keys cleanly to the active station
 * without triggering competing offhand/block-break/vanilla UI actions.
 */
public final class WorldViewInput {
    private WorldViewInput() {}

    public static void onMouseMove(StationBehavior behavior, StationBlockEntity station,
                                   FocusCursor cursor, double mouseX, double mouseY) {
        cursor.setPointer(mouseX, mouseY);
        if (behavior == null || station == null) return;
        PointerRay.Ray ray = PointerRay.rayForGui(mouseX, mouseY);
        behavior.onPointerMove(station, ray, cursor, mouseX, mouseY);
    }

    public static boolean onMouseDown(StationBehavior behavior, StationBlockEntity station,
                                      FocusCursor cursor, double mouseX, double mouseY, int button) {
        cursor.setPointer(mouseX, mouseY);
        if (behavior == null || station == null) return false;
        PointerRay.Ray ray = PointerRay.rayForGui(mouseX, mouseY);
        if (behavior.onMouseDown(station, ray, cursor, mouseX, mouseY, button)) {
            cursor.setDragging(button == GLFW.GLFW_MOUSE_BUTTON_LEFT);
            return true;
        }
        return false;
    }

    public static boolean onMouseDrag(StationBehavior behavior, StationBlockEntity station,
                                      FocusCursor cursor, double mouseX, double mouseY, int button,
                                      double dragX, double dragY) {
        cursor.setPointer(mouseX, mouseY);
        if (behavior == null || station == null) return false;
        double sens = ClientConfig.getDouble(ClientConfig.DRAG_SENSITIVITY, 1.0);
        PointerRay.Ray ray = PointerRay.rayForGui(mouseX, mouseY);
        return behavior.onMouseDrag(station, ray, cursor, mouseX, mouseY, button, dragX * sens, dragY * sens);
    }

    public static boolean onMouseUp(StationBehavior behavior, StationBlockEntity station,
                                    FocusCursor cursor, double mouseX, double mouseY, int button) {
        cursor.setPointer(mouseX, mouseY);
        cursor.setDragging(false);
        if (behavior == null || station == null) return false;
        PointerRay.Ray ray = PointerRay.rayForGui(mouseX, mouseY);
        return behavior.onMouseUp(station, ray, cursor, mouseX, mouseY, button);
    }

    public static boolean onMouseScroll(StationBehavior behavior, StationBlockEntity station,
                                        FocusCursor cursor, double mouseX, double mouseY, double delta) {
        cursor.setPointer(mouseX, mouseY);
        if (behavior == null || station == null) return false;
        PointerRay.Ray ray = PointerRay.rayForGui(mouseX, mouseY);
        return behavior.onMouseScroll(station, ray, delta);
    }

    public static boolean onKeyPress(StationBehavior behavior, StationBlockEntity station, int keyCode, int scanCode) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            StationFocus.exit("escape", true);
            return true;
        }
        if (FocusKeys.matches(FocusKeys.CAMERA_MODE, keyCode, scanCode)) {
            cycleCameraMode();
            return true;
        }
        if (FocusKeys.matches(FocusKeys.SWITCH_STATION, keyCode, scanCode)) {
            StationFocus.switchToNearbyStation();
            return true;
        }
        if (FocusKeys.matches(FocusKeys.CLASSIC_MENU, keyCode, scanCode) && station != null) {
            ClientWork.send(station.getBlockPos(), station.instanceId(), WorkAction.OPEN_CLASSIC_MENU);
            return true;
        }
        return behavior != null && station != null && behavior.onKeyPress(station, keyCode, scanCode);
    }

    public static boolean onKeyRelease(StationBehavior behavior, StationBlockEntity station, int keyCode, int scanCode) {
        return behavior != null && station != null && behavior.onKeyRelease(station, keyCode, scanCode);
    }

    public static void cycleCameraMode() {
        var current = ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC);
        var next = switch (current) {
            case CINEMATIC -> ClientConfig.FocusCameraMode.REDUCED_MOTION;
            case REDUCED_MOTION -> ClientConfig.FocusCameraMode.STATIONARY;
            case STATIONARY -> ClientConfig.FocusCameraMode.CINEMATIC;
        };
        try {
            ClientConfig.FOCUS_CAMERA_MODE.set(next);
            ClientConfig.FOCUS_CAMERA_MODE.save();
        } catch (IllegalStateException ignored) {}
        String key = switch (next) {
            case CINEMATIC -> "immersive_wool.camera.cinematic";
            case REDUCED_MOTION -> "immersive_wool.camera.reduced";
            case STATIONARY -> "immersive_wool.camera.stationary";
        };
        StationNotices.pushComponent(Component.translatable("immersive_wool.notice.camera_mode", Component.translatable(key)), false);
        StationFocus.refreshShotImmediate();
    }
}
