package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.client.renderer.WorkHands;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Forge client event bus bindings for pointer ray capture, camera framing, hand flush, and input isolation. */
public final class FocusEvents {
    private FocusEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        StationFocus.tick();
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            PointerRay.capture(event.getCamera(), event.getPoseStack().last().pose(), event.getProjectionMatrix());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            WorkHands.flush(event.getPoseStack(), event.getCamera().getPosition());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!StationFocus.overrideCamera()) return;
        float pt = (float) event.getPartialTick();
        event.setYaw(StationFocus.cameraYaw(pt));
        event.setPitch(StationFocus.cameraPitch(pt));
        event.setRoll(0f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (!StationFocus.overrideCamera()) return;
        event.setFOV(StationFocus.cameraFov(event.getFOV()));
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (StationFocus.isActive()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onGuiOverlayPre(RenderGuiOverlayEvent.Pre event) {
        if (!StationFocus.isActive()) return;
        if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInteractionTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        if (StationFocus.isActive()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
}
