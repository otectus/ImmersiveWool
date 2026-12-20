package com.otectus.immersivewool.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivewool.client.station.StationFocus;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps camera framing steady during precision craft work in station focus. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void immersiveWool$cancelBobInFocus(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        if (StationFocus.suppressViewBob()) {
            ci.cancel();
        }
    }
}
