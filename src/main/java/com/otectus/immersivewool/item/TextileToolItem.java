package com.otectus.immersivewool.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Hand Carders and the Weaver's Shuttle. Ordinary damageable tools: wear goes through {@link ItemStack#hurt}, so
 * Unbreaking and Mending behave normally; neither grants quality or output. No tiers in this version.
 */
public class TextileToolItem extends Item {
    public enum Kind { CARDERS, SHUTTLE }

    private final Kind kind;

    public TextileToolItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public boolean isValidRepairItem(ItemStack tool, ItemStack repair) {
        return repair.is(ItemTags.PLANKS);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String key = kind == Kind.CARDERS ? "tooltip.immersive_wool.hand_carders" : "tooltip.immersive_wool.weavers_shuttle";
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.immersive_wool.tool_wear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
