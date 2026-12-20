package com.otectus.immersivewool.harvest;

import com.otectus.immersivewool.data.FiberSource;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.registry.ModTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The one pure conversion service every harvest hook calls (spec 10). It replaces only the recognised wool stacks of a
 * supported source with same-colour Raw Fleece, preserving count; every other stack is returned untouched, count and
 * metadata included. It is idempotent: own fleece and imported raw material are never recognised drops. It never
 * mutates the list it is given.
 */
public final class HarvestConversion {
    public record Result(List<ItemStack> drops, int converted) {
        public boolean changed() {
            return converted > 0;
        }
    }

    public static Result convert(HarvestContext context, List<ItemStack> original) {
        Result unchanged = new Result(original, 0);
        if (context.entity().level().isClientSide()) return unchanged;
        if (original.isEmpty() || !HarvestOwnership.resolution().converts()) return unchanged;
        FiberSource source = sourceFor(context.entity().getType(), context.path());
        if (source == null) return unchanged;
        List<ItemStack> out = new ArrayList<>(original.size());
        int converted = 0;
        DyeColor firstColor = null;
        for (ItemStack stack : original) {
            DyeColor color = colorOf(source, context, stack);
            if (color == null) {
                out.add(stack);
                continue;
            }
            if (firstColor == null) firstColor = color;
            out.add(new ItemStack(ModItems.material(source.resultStage(), color), stack.getCount()));
            converted += stack.getCount();
        }
        if (converted > 0 && (context.path() == HarvestPath.FORGE_SHEAR || context.path() == HarvestPath.NATIVE_SHEAR)
                && context.entity().level() instanceof net.minecraft.server.level.ServerLevel srv) {
            DyeColor tuftColor = context.entity() instanceof Sheep sheep ? sheep.getColor()
                    : (firstColor != null ? firstColor : DyeColor.WHITE);
            var ent = context.entity();
            com.otectus.immersivewool.work.WorkNet.broadcastEffect(
                    srv,
                    ent.blockPosition(),
                    com.otectus.immersivewool.network.packet.StationEffectPacket.EffectKind.WOOL_TUFT,
                    true,
                    com.otectus.immersivewool.station.WheelStationLogic.colorRgb(tuftColor),
                    (float) ent.getX(),
                    (float) (ent.getY() + ent.getBbHeight() * 0.55),
                    (float) ent.getZ(),
                    Math.min(10, 4 + converted * 2)
            );
            srv.playSound(null, ent.blockPosition(),
                    com.otectus.immersivewool.registry.ModSounds.SHEAR_SNIP.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.42f, 1.05f);
        }
        return converted > 0 ? new Result(out, converted) : unchanged;
    }

    /** The native shear path spawns one wool item at a time: swap the item it is about to spawn, nothing else. */
    public static ItemLike convertNative(Sheep sheep, ItemLike wool) {
        Result result = convert(new HarvestContext(sheep, HarvestPath.NATIVE_SHEAR, null), List.of(new ItemStack(wool)));
        return result.changed() ? result.drops().get(0).getItem() : wool;
    }

    /** The applicable source for an entity type on a path, after explicit exclusion; null if none. */
    @Nullable
    public static FiberSource sourceFor(EntityType<?> type, HarvestPath path) {
        if (type.is(ModTags.FIBER_SOURCE_EXCLUSIONS)) return null;
        FiberSource source = WoolData.server().sourceFor(type);
        return source != null && source.paths().contains(path) ? source : null;
    }

    @Nullable
    private static DyeColor colorOf(FiberSource source, HarvestContext context, ItemStack stack) {
        if (stack.isEmpty() || stack.hasTag()) return null; // unknown metadata stays exactly as it was
        DyeColor mapped = source.drops().get(stack.getItem());
        if (mapped == null) return null;
        return switch (source.colorResolver()) {
            case DROP_ITEM -> mapped;
            case SHEEP_COLOR -> context.entity() instanceof Sheep sheep ? sheep.getColor() : null;
        };
    }

    private HarvestConversion() {}
}
