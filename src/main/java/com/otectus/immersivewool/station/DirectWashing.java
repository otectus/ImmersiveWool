package com.otectus.immersivewool.station;

import com.otectus.immersivewool.advancement.ModTriggers;
import com.otectus.immersivewool.item.FleeceItem;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.recipe.WashingRecipe;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The low-volume bootstrap route (spec 6, "Direct washing"): use Raw Fleece on a reachable water source block to wash
 * one fleece per accepted action, or up to four of the held stack while sneaking. Ray-traced to a source block through
 * the normal item-use path, so canceled interactions and protected areas are respected; the water is never consumed,
 * flowing water and dropped items never wash, and nothing reaches through walls.
 */
public final class DirectWashing {
    public static final int COOLDOWN_TICKS = 10;
    public static final int SNEAK_MAX = 4;

    public static boolean isWashTarget(Level level, Player player, ItemStack held, BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        FluidState fluid = level.getFluidState(hit.getBlockPos());
        return fluid.is(FluidTags.WATER) && fluid.isSource() && held.getItem() instanceof FleeceItem fleece && fleece.stage() == Stage.RAW;
    }

    /** Server side. Returns true if fleece was washed. */
    public static boolean wash(ServerPlayer player, InteractionHand hand, ItemStack held, BlockHitResult hit) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), held)) {
            player.displayClientMessage(Notice.of("wash.not_allowed").component().withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (player.getCooldowns().isOnCooldown(held.getItem())) return false;
        if (held.hasTag()) {
            player.displayClientMessage(Notice.of("foreign_data", held.getHoverName()).component().withStyle(ChatFormatting.RED), true);
            return false;
        }
        WashingRecipe recipe = RecipeIndex.get(level).washing(held.getItem());
        if (recipe == null) {
            player.displayClientMessage(Notice.of("wash.no_recipe", held.getHoverName()).component().withStyle(ChatFormatting.RED), true);
            return false;
        }
        int wanted = player.isShiftKeyDown() ? SNEAK_MAX : 1;
        int units = Math.min(wanted, held.getCount() / recipe.inputCount());
        if (units <= 0) return false;
        ItemStack result = recipe.result().copy();
        result.setCount(units * recipe.result().getCount());
        held.shrink(units * recipe.inputCount());
        ItemHandlerHelper.giveItemToPlayer(player, result.copy());
        for (DyeColor color : DyeColor.values()) {
            player.getCooldowns().addCooldown(ModItems.material(Stage.RAW, color), COOLDOWN_TICKS);
        }
        level.playSound(null, pos, ModSounds.WATER_SLOSH.get(), SoundSource.PLAYERS, 0.8F, 1.0F + level.random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 8 * units, 0.25, 0.05, 0.25, 0.1);
        player.displayClientMessage(Notice.of("wash.done", units * recipe.inputCount(), result.getCount(), result.getHoverName()).component(), true);
        ModTriggers.MILESTONE.trigger(player, "direct_wash");
        return true;
    }

    private DirectWashing() {}
}
