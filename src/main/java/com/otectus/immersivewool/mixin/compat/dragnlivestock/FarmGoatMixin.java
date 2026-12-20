package com.otectus.immersivewool.mixin.compat.dragnlivestock;

import com.otectus.immersivewool.compat.dragnlivestock.DragnLivestockAdapter;
import com.otectus.immersivewool.harvest.HarvestPath;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Converts {@code dragnlivestock:farm_goat} sheared and death wool drops to Raw Fleece when enabled. */
@Pseudo
@Mixin(targets = "com.dragn0007.dragnlivestock.entities.farm_goat.FarmGoat", remap = false)
public abstract class FarmGoatMixin {
    @Inject(method = "m_6071_(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), remap = false)
    private void immersiveWool$enterShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        DragnLivestockAdapter.enter((Entity) (Object) this, HarvestPath.NATIVE_SHEAR, player);
    }

    @Inject(method = "m_6071_(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At("RETURN"), remap = false)
    private void immersiveWool$exitShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        DragnLivestockAdapter.exit();
    }

    @Inject(method = "m_7472_(Lnet/minecraft/world/damagesource/DamageSource;IZ)V", at = @At("HEAD"), remap = false)
    private void immersiveWool$enterDeathLoot(DamageSource source, int looting, boolean hitByPlayer, CallbackInfo ci) {
        DragnLivestockAdapter.enter((Entity) (Object) this, HarvestPath.DEATH_LOOT, null);
    }

    @Inject(method = "m_7472_(Lnet/minecraft/world/damagesource/DamageSource;IZ)V", at = @At("RETURN"), remap = false)
    private void immersiveWool$exitDeathLoot(DamageSource source, int looting, boolean hitByPlayer, CallbackInfo ci) {
        DragnLivestockAdapter.exit();
    }

    @ModifyArg(method = "dropWoolByColorAndMarking()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/dragn0007/dragnlivestock/entities/farm_goat/FarmGoat;m_5552_(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",
                    remap = false),
            index = 0, remap = false)
    private ItemStack immersiveWool$convertWoolStack(ItemStack stack) {
        return DragnLivestockAdapter.convertStack((Entity) (Object) this, stack);
    }

    @ModifyArg(method = "dropWoolByColorAndMarking()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/dragn0007/dragnlivestock/entities/farm_goat/FarmGoat;m_20000_(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;",
                    remap = false),
            index = 0, remap = false)
    private ItemLike immersiveWool$convertWoolItem(ItemLike item) {
        return DragnLivestockAdapter.convertItemLike((Entity) (Object) this, item);
    }
}
