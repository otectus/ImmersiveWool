package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

/** Motion-synchronized sound triggers and continuous wheel loop playback. */
public final class WorkSounds {
    private static final Map<BlockPos, WheelLoop> WHEEL_LOOPS = new HashMap<>();

    private WorkSounds() {}

    public static void playAt(BlockPos pos, SoundEvent event, float volume, float pitch) {
        if (pos == null || event == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double scale = ClientConfig.getDouble(ClientConfig.STATION_VOLUME, 1.0);
        if (scale <= 0.001) return;
        mc.level.playLocalSound(
                pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5,
                event, SoundSource.BLOCKS,
                (float) (volume * scale), pitch, false
        );
    }

    public static void updateWheelLoop(BlockPos pos, float speedNorm, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || pos == null) return;
        WheelLoop existing = WHEEL_LOOPS.get(pos);
        if (!active || speedNorm <= 0.025f) {
            if (existing != null) {
                existing.fadeAndStop();
                WHEEL_LOOPS.remove(pos);
            }
            return;
        }
        if (existing == null || existing.isStopped()) {
            WheelLoop created = new WheelLoop(pos.immutable(), speedNorm);
            WHEEL_LOOPS.put(pos.immutable(), created);
            mc.getSoundManager().play(created);
        } else {
            existing.setTargetSpeed(speedNorm);
        }
    }

    public static void stopWheelLoop(BlockPos pos) {
        WheelLoop loop = WHEEL_LOOPS.remove(pos);
        if (loop != null) loop.fadeAndStop();
    }

    public static void stopAll() {
        for (WheelLoop loop : WHEEL_LOOPS.values()) {
            loop.fadeAndStop();
        }
        WHEEL_LOOPS.clear();
    }

    private static final class WheelLoop extends AbstractTickableSoundInstance {
        private final BlockPos pos;
        private float speedNorm;

        WheelLoop(BlockPos pos, float speedNorm) {
            super(ModSounds.WHEEL_LOOP.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.pos = pos;
            this.looping = true;
            this.delay = 0;
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.58;
            this.z = pos.getZ() + 0.5;
            setTargetSpeed(speedNorm);
        }

        void setTargetSpeed(float speed) {
            this.speedNorm = Math.max(0f, Math.min(1.5f, speed));
            double scale = ClientConfig.getDouble(ClientConfig.STATION_VOLUME, 1.0);
            this.volume = (float) (Math.min(0.65f, 0.14f + 0.45f * this.speedNorm) * scale);
            this.pitch = 0.72f + 0.58f * Math.min(1.1f, this.speedNorm);
        }

        void fadeAndStop() {
            this.looping = false;
            this.stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.level.isEmptyBlock(pos)) {
                WHEEL_LOOPS.remove(pos);
                stop();
            }
        }
    }
}
