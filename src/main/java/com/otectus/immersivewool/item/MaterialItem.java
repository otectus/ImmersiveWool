package com.otectus.immersivewool.item;

import com.otectus.immersivewool.material.Stage;
import net.minecraft.world.item.DyeColor;

/** An own material item: one stage, one vanilla colour, fixed by registration. */
public interface MaterialItem {
    Stage stage();

    DyeColor color();
}
