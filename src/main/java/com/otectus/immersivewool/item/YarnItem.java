package com.otectus.immersivewool.item;

import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Wool Yarn: one grade per stack, shown as a small emblem in the tooltip and station screens. */
public class YarnItem extends Item implements MaterialItem {
    private final DyeColor color;

    public YarnItem(DyeColor color, Properties properties) {
        super(properties);
        this.color = color;
    }

    @Override
    public Stage stage() {
        return Stage.YARN;
    }

    @Override
    public DyeColor color() {
        return color;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        YarnData.Read read = YarnData.read(stack);
        if (read.supported()) {
            YarnGrade grade = read.gradeOrStandard();
            tooltip.add(Component.translatable("tooltip.immersive_wool.grade", Component.translatable(grade.translationKey()))
                    .withStyle(gradeStyle(grade)));
        } else {
            tooltip.add(Component.translatable("tooltip.immersive_wool.grade_unsupported").withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("tooltip.immersive_wool.yarn").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.immersive_wool.yarn_to_string").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static ChatFormatting gradeStyle(YarnGrade grade) {
        return switch (grade) {
            case CRUDE -> ChatFormatting.GRAY;
            case STANDARD -> ChatFormatting.WHITE;
            case FINE -> ChatFormatting.AQUA;
            case MASTERWORK -> ChatFormatting.GOLD;
        };
    }
}
