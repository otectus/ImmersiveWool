package com.otectus.immersivewool.registry;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.menu.DryingRackMenu;
import com.otectus.immersivewool.menu.SpinningWheelMenu;
import com.otectus.immersivewool.menu.WashTubMenu;
import com.otectus.immersivewool.menu.WeaversLoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ImmersiveWool.MOD_ID);

    public static final RegistryObject<MenuType<WashTubMenu>> WASH_TUB = MENUS.register("wash_tub", () -> IForgeMenuType.create(WashTubMenu::client));
    public static final RegistryObject<MenuType<DryingRackMenu>> DRYING_RACK = MENUS.register("drying_rack", () -> IForgeMenuType.create(DryingRackMenu::client));
    public static final RegistryObject<MenuType<SpinningWheelMenu>> SPINNING_WHEEL = MENUS.register("spinning_wheel", () -> IForgeMenuType.create(SpinningWheelMenu::client));
    public static final RegistryObject<MenuType<WeaversLoomMenu>> WEAVERS_LOOM = MENUS.register("weavers_loom", () -> IForgeMenuType.create(WeaversLoomMenu::client));

    private ModMenus() {}
}
