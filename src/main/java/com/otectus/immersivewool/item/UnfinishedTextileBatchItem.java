package com.otectus.immersivewool.item;

import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The recovery item: exactly one job ledger, moved out of a broken or emptied station. It is not a source of fleece or
 * bonus, has no crafting recipe, is in no tag, and is never accepted by a station slot or automation. Installing it
 * into an idle compatible station moves the ledger back and consumes the item in the same server tick.
 */
public class UnfinishedTextileBatchItem extends Item {
    private static final String BATCH = "Batch";

    public UnfinishedTextileBatchItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(TextileJob job) {
        ItemStack stack = new ItemStack(ModItems.UNFINISHED_TEXTILE_BATCH.get());
        stack.getOrCreateTag().put(BATCH, job.save());
        return stack;
    }

    /** The ledger inside, or null if the stack carries none. */
    @Nullable
    public static TextileJob job(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(BATCH, Tag.TAG_COMPOUND)) return null;
        return TextileJob.load(tag.getCompound(BATCH));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TextileJob job = job(stack);
        if (job == null) {
            tooltip.add(Component.translatable("tooltip.immersive_wool.batch.empty").withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.add(Component.translatable("tooltip.immersive_wool.batch.operation", Component.translatable(job.operation.translationKey()))
                .withStyle(ChatFormatting.GOLD));
        if (job.isHeld()) {
            tooltip.add(Component.translatable("tooltip.immersive_wool.batch.held", job.heldReason).withStyle(ChatFormatting.RED));
        } else {
            if (job.color != null) {
                tooltip.add(Component.translatable("tooltip.immersive_wool.batch.color", Component.translatable("color.minecraft." + job.color.getName()))
                        .withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(Component.translatable("tooltip.immersive_wool.batch.quantity", job.units,
                    job.resultCount, job.resultTemplate.getHoverName()).withStyle(ChatFormatting.GRAY));
            int percent = job.operation.active()
                    ? (job.workStarted ? -1 : 0)
                    : job.passiveProgress() * 100 / SimMath.ONE;
            if (job.state == JobState.READY) {
                tooltip.add(Component.translatable("tooltip.immersive_wool.batch.ready").withStyle(ChatFormatting.GREEN));
            } else if (percent >= 0) {
                tooltip.add(Component.translatable("tooltip.immersive_wool.batch.progress", percent).withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(Component.translatable("tooltip.immersive_wool.batch.sealed").withStyle(ChatFormatting.GRAY));
            }
        }
        tooltip.add(Component.translatable("tooltip.immersive_wool.batch.station", Component.translatable(job.operation.station().translationKey()))
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tooltip.immersive_wool.batch.install").withStyle(ChatFormatting.DARK_GRAY));
    }
}
