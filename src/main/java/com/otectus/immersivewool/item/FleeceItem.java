package com.otectus.immersivewool.item;

import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.station.DirectWashing;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Raw, Wet and Clean Fleece. Raw Fleece can be washed directly at a water source (spec 6, "Direct washing"). */
public class FleeceItem extends Item implements MaterialItem {
    private final Stage stage;
    private final DyeColor color;

    public FleeceItem(Stage stage, DyeColor color, Properties properties) {
        super(properties);
        this.stage = stage;
        this.color = color;
    }

    @Override
    public Stage stage() {
        return stage;
    }

    @Override
    public DyeColor color() {
        return color;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (stage != Stage.RAW) return InteractionResultHolder.pass(held);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (!DirectWashing.isWashTarget(level, player, held, hit)) return InteractionResultHolder.pass(held);
        if (level.isClientSide()) return InteractionResultHolder.success(held);
        return DirectWashing.wash((ServerPlayer) player, hand, held, hit)
                ? InteractionResultHolder.consume(player.getItemInHand(hand))
                : InteractionResultHolder.fail(held);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.immersive_wool." + stage.serializedName() + "_fleece").withStyle(ChatFormatting.GRAY));
    }
}
