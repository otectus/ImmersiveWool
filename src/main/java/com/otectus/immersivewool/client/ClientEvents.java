package com.otectus.immersivewool.client;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.recipe.RecipeIndex;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;

/** Forge-bus client events: recipe index refresh, logout cleanup and the sound sliders. */
public final class ClientEvents {
    @SubscribeEvent
    public static void onRecipes(RecipesUpdatedEvent event) {
        RecipeIndex.clear(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientSession.clear();
        com.otectus.immersivewool.client.station.StationFocus.forceClear();
        com.otectus.immersivewool.client.station.ClientWork.clear();
        com.otectus.immersivewool.client.station.WorkSounds.stopAll();
        com.otectus.immersivewool.client.station.PointerRay.clear();
        StationNotices.clear();
        EffectiveSettings.setClient(EffectiveSettings.DEFAULTS);
        WoolData.publishClient(WoolData.BUILTIN);
        RecipeIndex.clear(true);
    }

    /** Scales this mod's sounds by the station/session volume sliders. */
    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || !ImmersiveWool.MOD_ID.equals(sound.getLocation().getNamespace())) return;
        if (sound instanceof net.minecraft.client.resources.sounds.TickableSoundInstance) return;
        double scale = sound.isRelative() ? ClientConfig.SESSION_VOLUME.get() : ClientConfig.STATION_VOLUME.get();
        if (scale >= 0.999) return;
        event.setSound(scale <= 0.001 ? null : new Scaled(sound, (float) scale));
    }

    /** A sound instance whose volume is scaled after it resolves; everything else delegates. */
    private record Scaled(SoundInstance delegate, float scale) implements SoundInstance {
        @Override
        public ResourceLocation getLocation() {
            return delegate.getLocation();
        }

        @Override
        public @Nullable WeighedSoundEvents resolve(SoundManager manager) {
            return delegate.resolve(manager);
        }

        @Override
        public Sound getSound() {
            return delegate.getSound();
        }

        @Override
        public SoundSource getSource() {
            return delegate.getSource();
        }

        @Override
        public boolean isLooping() {
            return delegate.isLooping();
        }

        @Override
        public boolean isRelative() {
            return delegate.isRelative();
        }

        @Override
        public int getDelay() {
            return delegate.getDelay();
        }

        @Override
        public float getVolume() {
            return delegate.getVolume() * scale;
        }

        @Override
        public float getPitch() {
            return delegate.getPitch();
        }

        @Override
        public double getX() {
            return delegate.getX();
        }

        @Override
        public double getY() {
            return delegate.getY();
        }

        @Override
        public double getZ() {
            return delegate.getZ();
        }

        @Override
        public Attenuation getAttenuation() {
            return delegate.getAttenuation();
        }
    }

    private ClientEvents() {}
}
