package com.otectus.immersivewool;

import com.mojang.logging.LogUtils;
import com.otectus.immersivewool.advancement.ModTriggers;
import com.otectus.immersivewool.client.ClientSetup;
import com.otectus.immersivewool.compat.dragnlivestock.DragnLivestockAdapter;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.config.ServerConfig;
import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.registry.ModBlockEntities;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModCreativeTabs;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.registry.ModLootModifiers;
import com.otectus.immersivewool.registry.ModMenus;
import com.otectus.immersivewool.registry.ModRecipeSerializers;
import com.otectus.immersivewool.registry.ModRecipeTypes;
import com.otectus.immersivewool.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Immersive Wool: shear, wash, dry, card and spin, weave and pack. Registration on the mod bus; gameplay on the Forge
 * bus ({@code event.CommonEvents}); client code reached only through {@link DistExecutor}.
 */
@Mod(ImmersiveWool.MOD_ID)
public class ImmersiveWool {
    public static final String MOD_ID = "immersive_wool";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImmersiveWool() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModRecipeTypes.RECIPE_TYPES.register(modBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModLootModifiers.LOOT_MODIFIERS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        modBus.addListener(this::commonSetup);
        modBus.addListener(com.otectus.immersivewool.event.ModEvents::onConfig);
        modBus.addListener(com.otectus.immersivewool.event.ModEvents::onConfigReload);
        if (ModList.get().isLoaded("dragnlivestock")) DragnLivestockAdapter.register();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSetup.init(modBus));
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            ModTriggers.register();
        });
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
