package com.otectus.immersivewool.api;

import com.otectus.immersivewool.job.Operation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Optional gate consulted on the server before a player-started job reserves anything. Return a localized reason to
 * refuse (nothing is consumed), or null to allow. Gates are never consulted for automation-started passive jobs.
 * Exceptions thrown by a gate are caught and logged; the job is then allowed, so a broken gate can not lock a world.
 */
@FunctionalInterface
public interface IWoolRecipeGate {
    @Nullable
    Component deny(ServerPlayer player, Operation operation, @Nullable ResourceLocation recipeId);
}
