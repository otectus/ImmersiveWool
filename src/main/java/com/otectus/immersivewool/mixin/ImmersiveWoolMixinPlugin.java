package com.otectus.immersivewool.mixin;

import net.minecraftforge.fml.loading.LoadingModList;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Gates optional mod compatibility mixins under {@code com.otectus.immersivewool.mixin.compat.<modid>.*} so
 * Immersive Wool loads cleanly whether those external mods are present or absent.
 */
public final class ImmersiveWoolMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        LoadingModList modList = LoadingModList.get();
        return shouldApplyCompatMixin(mixinClassName, modId -> modList != null && modList.getModFileById(modId) != null);
    }

    public static boolean shouldApplyCompatMixin(String mixinClassName, Predicate<String> isModLoaded) {
        String modId = compatModId(mixinClassName);
        return modId == null || isModLoaded.test(modId);
    }

    @Nullable
    static String compatModId(String mixinClassName) {
        int marker = mixinClassName.indexOf(".compat.");
        if (marker < 0) return null;
        String rest = mixinClassName.substring(marker + ".compat.".length());
        int dot = rest.indexOf('.');
        return dot > 0 ? rest.substring(0, dot) : null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
