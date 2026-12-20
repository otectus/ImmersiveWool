package com.otectus.immersivewool.station;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A player-facing message: a translation key under {@code notice.immersive_wool.} plus arguments. Plain names only;
 * never serializer names, packet states or NBT terms (spec 17, "Information hierarchy").
 */
public record Notice(String key, Object... args) {
    public static Notice of(String key, Object... args) {
        return new Notice(key, args);
    }

    public MutableComponent component() {
        return Component.translatable("notice.immersive_wool." + key, args);
    }
}
