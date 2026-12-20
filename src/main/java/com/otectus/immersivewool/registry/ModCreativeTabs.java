package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ImmersiveWool.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.immersive_wool"))
            .icon(() -> new ItemStack(ModItems.SPINNING_WHEEL.get()))
            .displayItems((params, output) -> {
                output.accept(ModItems.WASH_TUB.get());
                output.accept(ModItems.DRYING_RACK.get());
                output.accept(ModItems.SPINNING_WHEEL.get());
                output.accept(ModItems.WEAVERS_LOOM.get());
                output.accept(ModItems.HAND_CARDERS.get());
                output.accept(ModItems.WEAVERS_SHUTTLE.get());
                output.accept(ModItems.WOOLWORKERS_NOTES.get());
                ModItems.ALL_MATERIALS.forEach(item -> output.accept(item.get()));
            })
            .build());

    private ModCreativeTabs() {}
}
