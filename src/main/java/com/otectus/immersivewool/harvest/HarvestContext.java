package com.otectus.immersivewool.harvest;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Where a set of harvested stacks came from. {@code player} is the shearing player on the Forge path, null for
 * dispensers, other machines and death loot.
 */
public record HarvestContext(Entity entity, HarvestPath path, @Nullable Player player) {}
