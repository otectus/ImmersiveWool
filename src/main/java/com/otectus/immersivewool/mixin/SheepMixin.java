package com.otectus.immersivewool.mixin;

import com.otectus.immersivewool.harvest.HarvestContext;
import com.otectus.immersivewool.harvest.HarvestConversion;
import com.otectus.immersivewool.harvest.HarvestPath;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * The two sheep harvest paths of Forge 47.4.23 (verified by decompiling the mapped jar, docs/ARCHITECTURE.md):
 * <ul>
 *   <li>{@code onSheared} (Forge's {@code IForgeShearable}, called by {@code ShearsItem#interactLivingEntity} and
 *   Forge-aware tools): the returned stacks are transformed after vanilla decided readiness, sheared state and count.
 *   The method is never called a second time and its sound, game event and state change are untouched.</li>
 *   <li>{@code shear(SoundSource)} (vanilla {@code Shearable}, used by dispensers): only the item argument of its
 *   {@code spawnAtLocation(ItemLike, int)} call is swapped, so position, motion, sound and events stay native.</li>
 * </ul>
 */
@Mixin(Sheep.class)
public abstract class SheepMixin {
    @Inject(method = "onSheared", at = @At("RETURN"), cancellable = true, remap = false)
    private void immersiveWool$convertForgeShear(@Nullable Player player, ItemStack tool, Level level, BlockPos pos, int fortune,
                                                 CallbackInfoReturnable<List<ItemStack>> cir) {
        if (level.isClientSide()) return;
        HarvestConversion.Result result = HarvestConversion.convert(
                new HarvestContext((Sheep) (Object) this, HarvestPath.FORGE_SHEAR, player), cir.getReturnValue());
        if (result.changed()) cir.setReturnValue(result.drops());
    }

    @ModifyArg(method = "shear", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/animal/Sheep;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;"),
            index = 0)
    private ItemLike immersiveWool$convertNativeShear(ItemLike wool) {
        Sheep self = (Sheep) (Object) this;
        if (self.level().isClientSide()) return wool;
        return HarvestConversion.convertNative(self, wool);
    }
}
