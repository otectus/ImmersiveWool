package com.otectus.immersivewool.api;

import com.otectus.immersivewool.job.Operation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Optional timing/control assistance for a player (for example a skill mod's perk). The value is a factor of at least
 * 1.0; the server takes the largest of the player's own request and every provider, then caps it at
 * {@code accessibility.maxTimingAssist}. It can only broaden windows and slow drift: it is never an output multiplier,
 * and the best attainable score stays 100.
 */
@FunctionalInterface
public interface IWoolAssistProvider {
    double assistFactor(ServerPlayer player, Operation operation);
}
