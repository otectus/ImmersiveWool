package com.otectus.immersivewool.api;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.harvest.HarvestContext;
import com.otectus.immersivewool.harvest.HarvestConversion;
import com.otectus.immersivewool.harvest.HarvestPath;
import com.otectus.immersivewool.item.YarnItem;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.SimMath;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The small stable API (docs/API.md). Read-only views, explicit registration and two completion events
 * ({@link WoolSpunEvent}, {@link TextileWovenEvent}). Register from your mod constructor or common setup.
 */
public final class ImmersiveWoolAPI {
    public static final int API_VERSION = 1;

    private static final List<IWoolRecipeGate> GATES = new CopyOnWriteArrayList<>();
    private static final List<IWoolAssistProvider> ASSISTS = new CopyOnWriteArrayList<>();
    private static final List<SourceAdapterDeclaration> ADAPTERS = new CopyOnWriteArrayList<>();

    /**
     * The grade of an Immersive Wool yarn stack. Empty for anything else, and for yarn whose grade data comes from a
     * newer version (such yarn is never silently treated as any grade). A yarn stack without grade data is Standard.
     */
    public static Optional<YarnGrade> readYarnGrade(ItemStack stack) {
        if (!(stack.getItem() instanceof YarnItem)) return Optional.empty();
        YarnData.Read read = YarnData.read(stack);
        return read.supported() ? Optional.of(read.gradeOrStandard()) : Optional.empty();
    }

    public static void registerRecipeGate(IWoolRecipeGate gate) {
        GATES.add(gate);
    }

    public static void registerAssistProvider(IWoolAssistProvider provider) {
        ASSISTS.add(provider);
    }

    public static void registerSourceAdapter(SourceAdapterDeclaration declaration) {
        ADAPTERS.add(declaration);
    }

    public static List<SourceAdapterDeclaration> sourceAdapters() {
        return List.copyOf(ADAPTERS);
    }

    /**
     * For mods with their own harvest paths: converts the stacks their path is about to drop exactly as the built-in
     * hooks do (same ownership resolution, sources and exclusions). Returns a new list; the input is never mutated.
     * Call once per harvest, on the logical server.
     */
    public static List<ItemStack> convertHarvest(Entity source, HarvestPath path, @Nullable ServerPlayer player, List<ItemStack> drops) {
        return HarvestConversion.convert(new HarvestContext(source, path, player), drops).drops();
    }

    // ------------------------------------------------------------------------------------------------- internal

    /** First denial from any gate, or null. */
    @Nullable
    public static Component checkGates(ServerPlayer player, Operation operation, @Nullable ResourceLocation recipeId) {
        for (IWoolRecipeGate gate : GATES) {
            try {
                Component denial = gate.deny(player, operation, recipeId);
                if (denial != null) return denial;
            } catch (RuntimeException e) {
                ImmersiveWool.LOGGER.error("Immersive Wool recipe gate {} failed; allowing the job", gate, e);
            }
        }
        return null;
    }

    /** The largest provider factor in per-mille (at least 1000); the server caps it afterwards. */
    public static int providedAssist(ServerPlayer player, Operation operation) {
        int best = SimMath.ASSIST_NONE;
        for (IWoolAssistProvider provider : ASSISTS) {
            try {
                double factor = provider.assistFactor(player, operation);
                if (Double.isFinite(factor)) best = Math.max(best, (int) Math.round(factor * 1000));
            } catch (RuntimeException e) {
                ImmersiveWool.LOGGER.error("Immersive Wool assist provider {} failed; ignoring it", provider, e);
            }
        }
        return SimMath.clampAssist(best);
    }

    private ImmersiveWoolAPI() {}
}
