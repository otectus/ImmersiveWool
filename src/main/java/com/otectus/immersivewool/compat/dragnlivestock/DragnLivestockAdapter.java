package com.otectus.immersivewool.compat.dragnlivestock;

import com.otectus.immersivewool.api.ImmersiveWoolAPI;
import com.otectus.immersivewool.api.SourceAdapterDeclaration;
import com.otectus.immersivewool.harvest.HarvestContext;
import com.otectus.immersivewool.harvest.HarvestConversion;
import com.otectus.immersivewool.harvest.HarvestPath;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Optional runtime adapter for DragN's Livestock Overhaul ({@code dragnlivestock}).
 *
 * <p>Uses only vanilla and Immersive Wool types so it never classloads {@code com.dragn0007.*} when absent.
 */
public final class DragnLivestockAdapter {
    private static final ThreadLocal<HarvestContext> ACTIVE_CONTEXT = new ThreadLocal<>();

    public static void register() {
        ImmersiveWoolAPI.registerSourceAdapter(new SourceAdapterDeclaration(
                "dragnlivestock",
                "4.x",
                Set.of(HarvestPath.NATIVE_SHEAR, HarvestPath.DEATH_LOOT),
                true,
                "DragN's Livestock Overhaul OSheep, OLlama, OGoat and FarmGoat wool drops"));
    }

    public static void enter(Entity entity, HarvestPath path, @Nullable Player player) {
        ACTIVE_CONTEXT.set(new HarvestContext(entity, path, player));
    }

    public static void exit() {
        ACTIVE_CONTEXT.remove();
    }

    public static ItemStack convertStack(Entity self, ItemStack stack) {
        if (self.level().isClientSide() || stack.isEmpty()) return stack;
        HarvestContext ctx = contextFor(self);
        HarvestConversion.Result result = HarvestConversion.convert(ctx, List.of(stack));
        return result.changed() ? result.drops().get(0) : stack;
    }

    public static ItemLike convertItemLike(Entity self, ItemLike item) {
        if (self.level().isClientSide() || item == null) return item;
        HarvestContext ctx = contextFor(self);
        HarvestConversion.Result result = HarvestConversion.convert(ctx, List.of(new ItemStack(item)));
        return result.changed() ? result.drops().get(0).getItem() : item;
    }

    private static HarvestContext contextFor(Entity self) {
        HarvestContext ctx = ACTIVE_CONTEXT.get();
        if (ctx != null && ctx.entity() == self) return ctx;
        return new HarvestContext(self, HarvestPath.NATIVE_SHEAR, null);
    }

    private DragnLivestockAdapter() {}
}
