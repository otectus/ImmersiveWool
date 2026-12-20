package com.otectus.immersivewool.client;

import com.otectus.immersivewool.client.renderer.StationRenderers;
import com.otectus.immersivewool.client.screen.DryingRackScreen;
import com.otectus.immersivewool.client.screen.SpinningWheelScreen;
import com.otectus.immersivewool.client.screen.WashTubScreen;
import com.otectus.immersivewool.client.screen.WeaversLoomScreen;
import com.otectus.immersivewool.client.screen.Panels;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.registry.ModBlockEntities;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.registry.ModMenus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only registration, reached from the mod constructor through DistExecutor. */
public final class ClientSetup {
    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::clientSetup);
        modBus.addListener(ClientSetup::renderers);
        modBus.addListener(ClientSetup::keys);
        modBus.addListener(ClientSetup::itemColors);
        modBus.<net.minecraftforge.client.event.RegisterClientReloadListenersEvent>addListener(
                event -> event.registerReloadListener(com.otectus.immersivewool.client.station.StationShots.INSTANCE));
        MinecraftForge.EVENT_BUS.register(ClientEvents.class);
        MinecraftForge.EVENT_BUS.register(com.otectus.immersivewool.client.station.FocusEvents.class);
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new com.otectus.immersivewool.client.screen.AccessibilityScreen(parent)));
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.WASH_TUB.get(), WashTubScreen::new);
            MenuScreens.register(ModMenus.DRYING_RACK.get(), DryingRackScreen::new);
            MenuScreens.register(ModMenus.SPINNING_WHEEL.get(), SpinningWheelScreen::new);
            MenuScreens.register(ModMenus.WEAVERS_LOOM.get(), WeaversLoomScreen::new);
        });
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.WASH_TUB.get(), StationRenderers.WashTub::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DRYING_RACK.get(), StationRenderers.DryingRack::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SPINNING_WHEEL.get(), StationRenderers.SpinningWheel::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WEAVERS_LOOM.get(), StationRenderers.WeaversLoom::new);
    }

    private static void keys(RegisterKeyMappingsEvent event) {
        for (KeyMapping mapping : KeyBindings.all()) event.register(mapping);
    }

    /**
     * One shared greyscale texture per stage, tinted per colour on layer 0 (layer 1 holds untinted outline and detail,
     * so pale yarn stays readable on pale backgrounds). Wet fleece is tinted darker, raw fleece slightly dingy.
     */
    private static void itemColors(RegisterColorHandlersEvent.Item event) {
        Item[] items = ModItems.ALL_MATERIALS.stream().map(r -> r.get()).toArray(Item[]::new);
        event.register((stack, layer) -> {
            if (layer != 0 || !(stack.getItem() instanceof MaterialItem material)) return 0xFFFFFFFF;
            int rgb = Panels.dyeRgb(material.color());
            float factor = material.stage() == Stage.WET ? 0.68F : material.stage() == Stage.RAW ? 0.9F : 1.0F;
            return 0xFF000000 | Panels.darken(rgb, factor);
        }, items);
    }

    private ClientSetup() {}
}
