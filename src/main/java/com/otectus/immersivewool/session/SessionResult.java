package com.otectus.immersivewool.session;

import net.minecraft.network.FriendlyByteBuf;

/**
 * What the result panel shows after a completed session: the craftsmanship inputs and the output, base and bonus
 * separately. {@code -1} marks a value that does not apply (a spinning job has no weaving score).
 */
public record SessionResult(int kind, int score, int grade, int yarnScore, int weavingScore, int craftsmanship,
                            int baseOutput, int bonusOutput, int maxBonus) {
    public static final int SPINNING = 0;
    public static final int WEAVING = 1;

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeVarInt(score);
        buf.writeVarInt(grade);
        buf.writeVarInt(yarnScore);
        buf.writeVarInt(weavingScore);
        buf.writeVarInt(craftsmanship);
        buf.writeVarInt(baseOutput);
        buf.writeVarInt(bonusOutput);
        buf.writeVarInt(maxBonus);
    }

    public static SessionResult read(FriendlyByteBuf buf) {
        return new SessionResult(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }
}
