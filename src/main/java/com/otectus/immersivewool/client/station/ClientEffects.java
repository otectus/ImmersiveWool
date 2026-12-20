package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.network.packet.StationEffectPacket;
import com.otectus.immersivewool.station.StationFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Brief physical fiber, water, and dye particles anchored at real contact geometry. */
public final class ClientEffects {
    private ClientEffects() {}

    public static void handle(StationEffectPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Vec3 base = resolvePos(level, pkt.pos(), pkt.worldCoords(), pkt.x(), pkt.y(), pkt.z());
        int count = Math.max(1, Math.min(20, pkt.count()));
        var rng = level.random;

        float r = ((pkt.colorRgb() >> 16) & 0xFF) / 255f;
        float g = ((pkt.colorRgb() >> 8) & 0xFF) / 255f;
        float b = (pkt.colorRgb() & 0xFF) / 255f;
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(r, g, b), 0.72f);

        for (int i = 0; i < count; i++) {
            double ox = (rng.nextDouble() - 0.5) * 0.14;
            double oy = (rng.nextDouble() - 0.5) * 0.09;
            double oz = (rng.nextDouble() - 0.5) * 0.14;
            switch (pkt.kind()) {
                case WOOL_TUFT, CARD_FIBER, SPIN_DUST ->
                        level.addParticle(dust, base.x + ox, base.y + oy, base.z + oz,
                                (rng.nextDouble() - 0.5) * 0.03, 0.02 + rng.nextDouble() * 0.02, (rng.nextDouble() - 0.5) * 0.03);
                case WATER_SPLASH ->
                        level.addParticle(ParticleTypes.SPLASH, base.x + ox, base.y + oy, base.z + oz,
                                (rng.nextDouble() - 0.5) * 0.08, 0.08, (rng.nextDouble() - 0.5) * 0.08);
                case WATER_DRIP ->
                        level.addParticle(ParticleTypes.FALLING_WATER, base.x + ox * 1.4, base.y, base.z + oz * 1.4,
                                0.0, -0.02, 0.0);
                case DYE_SWIRL ->
                        level.addParticle(new DustParticleOptions(new Vector3f(r, g, b), 0.95f),
                                base.x + ox, base.y + oy, base.z + oz, 0.0, 0.015, 0.0);
                case SHUTTLE_SPARK ->
                        level.addParticle(new DustParticleOptions(new Vector3f(r, g, b), 0.6f),
                                base.x + ox, base.y + oy, base.z + oz,
                                (rng.nextDouble() - 0.5) * 0.02, 0.01, (rng.nextDouble() - 0.5) * 0.02);
            }
        }
    }

    private static Vec3 resolvePos(Level level, BlockPos pos, boolean worldCoords, float x, float y, float z) {
        if (worldCoords) {
            return new Vec3(x, y, z);
        }
        BlockState state = level.getBlockState(pos);
        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : Direction.NORTH;
        return StationFrame.localToWorld(pos, facing, x, y, z);
    }
}
