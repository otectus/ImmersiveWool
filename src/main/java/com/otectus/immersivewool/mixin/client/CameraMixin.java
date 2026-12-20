package com.otectus.immersivewool.mixin.client;

import com.otectus.immersivewool.client.station.StationFocus;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies smooth composed station camera framing when hands-on station focus is active
 * in CINEMATIC or REDUCED_MOTION modes, without hiding walls or moving the player.
 */
@Mixin(value = Camera.class, priority = 2100)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void immersiveWool$applyStationFocus(BlockGetter level, Entity entity, boolean detached,
                                                 boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (detached || !StationFocus.overrideCamera()) {
            return;
        }
        Vec3 pos = StationFocus.cameraPos(partialTick);
        this.setRotation(StationFocus.cameraYaw(partialTick), StationFocus.cameraPitch(partialTick));
        this.setPosition(pos.x, pos.y, pos.z);
        this.detached = false;
    }
}
