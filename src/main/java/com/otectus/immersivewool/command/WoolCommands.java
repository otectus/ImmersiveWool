package com.otectus.immersivewool.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.otectus.immersivewool.api.ImmersiveWoolAPI;
import com.otectus.immersivewool.api.SourceAdapterDeclaration;
import com.otectus.immersivewool.blockentity.ActiveStationBlockEntity;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.compat.extrasteps.ExternalColors;
import com.otectus.immersivewool.compat.extrasteps.ExtraStepsAdapter;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.FiberSource;
import com.otectus.immersivewool.data.ImportMapping;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.event.StringRecipeRouting;
import com.otectus.immersivewool.harvest.HarvestOwnership;
import com.otectus.immersivewool.harvest.HarvestPath;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.item.YarnItem;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.OpenScreenPacket;
import com.otectus.immersivewool.recipe.ImportResolver;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.registry.ModTags;
import com.otectus.immersivewool.session.ActiveSession;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collection;
import java.util.List;

/**
 * {@code /immersivewool}: report, inspect, sources, sessions, reload, practice. Operator-only views (level 2) expose
 * internals; players get the short inspection and practice. No subcommand advances production, duplicates recovery
 * items or claims a job.
 */
public final class WoolCommands {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("immersivewool")
                .then(Commands.literal("report").requires(s -> s.hasPermission(2)).executes(WoolCommands::report))
                .then(Commands.literal("sources").requires(s -> s.hasPermission(2)).executes(WoolCommands::sources))
                .then(Commands.literal("sessions").requires(s -> s.hasPermission(2)).executes(WoolCommands::sessions))
                .then(Commands.literal("reload").requires(s -> s.hasPermission(2)).executes(WoolCommands::reload))
                .then(Commands.literal("inspect").executes(WoolCommands::inspect))
                .then(Commands.literal("practice")
                        .then(Commands.literal("spinning").executes(c -> practice(c, OpenScreenPacket.PRACTICE_SPINNING)))
                        .then(Commands.literal("weaving").executes(c -> practice(c, OpenScreenPacket.PRACTICE_WEAVING)))));
    }

    private static void line(CommandSourceStack source, MutableComponent text) {
        source.sendSuccess(() -> text, false);
    }

    private static MutableComponent kv(String key, Object value) {
        return Component.literal(key + ": ").withStyle(ChatFormatting.GRAY).append(Component.literal(String.valueOf(value)).withStyle(ChatFormatting.WHITE));
    }

    private static int report(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        EffectiveSettings settings = EffectiveSettings.server();
        HarvestOwnership.Resolution owner = HarvestOwnership.resolution();
        WoolData data = WoolData.server();
        RecipeIndex index = RecipeIndex.get(source.getServer().getRecipeManager(), false);
        line(source, Component.literal("Immersive Wool report").withStyle(ChatFormatting.GOLD));
        line(source, kv("source owner", owner.status() + " - " + owner.detail()));
        line(source, kv("acquisition.mode / compat.harvestOwner", settings.acquisitionMode() + " / " + settings.harvestOwnerSetting()));
        line(source, kv("string to wool", StringRecipeRouting.status()));
        line(source, kv("multipliers wash/dry/dye", settings.washTimeMultiplier() + " / " + settings.dryTimeMultiplier() + " / " + settings.dyeTimeMultiplier()));
        line(source, kv("batch units / max bonus % / assist cap", settings.activeBatchUnits() + " / " + settings.maxBonusPercent() + " / " + settings.maxAssistPermille() / 1000.0));
        line(source, kv("passive processing / auto unravel / xp", settings.passiveProcessing() + " / " + settings.unraveling() + " / " + settings.experience()));
        line(source, kv("data generation", data.generation() + " (" + data.spinningProfiles().size() + " spinning, "
                + data.weavingProfiles().size() + " weaving profiles, " + data.fiberSources().size() + " sources, "
                + data.importMappings().size() + " import mappings)"));
        line(source, kv("recipes indexed", index.acceptedCount() + " accepted, " + index.problems().size() + " rejected or conflicting"));
        List<String> gaps = index.coverageGaps();
        line(source, kv("core chain coverage", gaps.isEmpty() ? "all 16 colours complete" : String.join(", ", gaps)));
        for (String problem : index.problems().stream().limit(8).toList()) line(source, Component.literal("  recipe: " + problem).withStyle(ChatFormatting.YELLOW));
        for (String problem : data.problems().stream().limit(8).toList()) line(source, Component.literal("  data: " + problem).withStyle(ChatFormatting.YELLOW));
        boolean extraSteps = ExtraStepsAdapter.isLoaded();
        line(source, kv("Extra Steps", extraSteps ? "detected " + ExtraStepsAdapter.version() + ", skipWoolProcess="
                + ExtraStepsAdapter.skipWoolProcess().map(String::valueOf).orElse("unreadable") + " (experimental, unverified build)" : "not installed"));
        line(source, kv("imports", settings.extraStepsImports() ? (data.importMappings().isEmpty() ? "enabled, no mapping loaded" : "enabled") : "disabled"));
        String collisions = ExternalColors.collisions();
        if (!collisions.isEmpty()) line(source, Component.literal("  colour table collisions: " + collisions).withStyle(ChatFormatting.RED));
        for (String warning : loopWarnings(source.getServer())) line(source, Component.literal("  loop: " + warning).withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    /**
     * Known reverse recipes that could form a positive loop with the shipped economy: anything that crafts own fleece
     * or graded yarn from vanilla wool or string. Arbitrary datapacks are not proven loop-free; this is a diagnostic.
     */
    public static List<String> loopWarnings(MinecraftServer server) {
        List<String> warnings = new java.util.ArrayList<>();
        for (var recipe : server.getRecipeManager().getRecipes()) {
            ItemStack result = recipe.getResultItem(server.registryAccess());
            if (result.isEmpty() || !(result.getItem() instanceof MaterialItem)) continue;
            if (recipe.getId().getNamespace().equals("immersive_wool") && recipe.getType() != net.minecraft.world.item.crafting.RecipeType.CRAFTING) continue;
            for (var ingredient : recipe.getIngredients()) {
                for (ItemStack stack : ingredient.getItems()) {
                    if (stack.is(net.minecraft.tags.ItemTags.WOOL) || stack.is(net.minecraft.world.item.Items.STRING) || stack.is(net.minecraft.tags.ItemTags.WOOL_CARPETS)) {
                        warnings.add(recipe.getId() + " makes " + ForgeRegistries.ITEMS.getKey(result.getItem()) + " from " + ForgeRegistries.ITEMS.getKey(stack.getItem()));
                        break;
                    }
                }
            }
        }
        return warnings;
    }

    private static int sources(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        line(source, Component.literal("Fiber sources (mapping defined vs. harvest path implemented/tested)").withStyle(ChatFormatting.GOLD));
        for (FiberSource fiber : WoolData.server().fiberSources()) {
            line(source, kv(fiber.id().toString(), "priority " + fiber.priority() + ", " + fiber.drops().size() + " drops, resolver "
                    + fiber.colorResolver().serializedName()));
            for (ResourceLocation entity : fiber.entityIds()) {
                EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(entity);
                for (HarvestPath path : fiber.paths()) {
                    line(source, Component.literal("  " + entity + " / " + path.serializedName() + ": " + pathStatus(type, path)));
                }
            }
            for (var tag : fiber.entityTags()) line(source, Component.literal("  #" + tag.location() + ": mapping defined (tag members are checked per entity)"));
        }
        for (SourceAdapterDeclaration adapter : ImmersiveWoolAPI.sourceAdapters()) {
            line(source, kv("adapter " + adapter.modId(), adapter.supportedVersions() + ", paths " + adapter.implementedPaths()
                    + (adapter.tested() ? ", tested" : ", untested") + " - " + adapter.description()));
        }
        return 1;
    }

    /** What the built-in hooks and registered adapters really cover for an entity type on a path. */
    public static String pathStatus(EntityType<?> type, HarvestPath path) {
        if (type == null) return "unknown entity";
        if (type.is(ModTags.FIBER_SOURCE_EXCLUSIONS)) return "excluded";
        boolean sheep = type == EntityType.SHEEP;
        ResourceLocation key = EntityType.getKey(type);
        if (key != null) {
            for (SourceAdapterDeclaration adapter : ImmersiveWoolAPI.sourceAdapters()) {
                if (adapter.modId().equals(key.getNamespace()) && adapter.implementedPaths().contains(path)) {
                    return "implemented" + (adapter.tested() ? " and tested" : "") + " (" + adapter.modId() + " adapter)";
                }
            }
        }
        return switch (path) {
            case FORGE_SHEAR, NATIVE_SHEAR -> sheep ? "implemented and tested (Sheep hooks)" : "mapping defined; no hook for this entity (needs an adapter)";
            case DEATH_LOOT -> type.is(ModTags.FIBER_SOURCE_CANDIDATES)
                    ? (sheep ? "implemented and tested (loot modifier)" : "implemented (loot modifier); untested for this entity")
                    : "mapping defined; entity not in #immersive_wool:fiber_source_candidates";
        };
    }

    private static int sessions(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Collection<ActiveSession> sessions = SessionManager.sessions();
        line(source, Component.literal("Active sessions: " + sessions.size()).withStyle(ChatFormatting.GOLD));
        sessions.stream().limit(32).forEach(s -> line(source, Component.literal("  #" + s.id() + " " + s.controllerName() + " at "
                + s.station().pos().toShortString() + " in " + s.station().dimension().location() + ", step " + s.sim().step()
                + (s.paused() ? " (paused)" : "") + (s.countIn() > 0 ? " (count-in)" : ""))));
        return sessions.size();
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        PackRepository packs = server.getPackRepository();
        packs.reload();
        Collection<String> selected = packs.getSelectedIds();
        context.getSource().sendSuccess(() -> Component.literal("Reloading data packs (Immersive Wool data reloads with them)"), true);
        server.reloadResources(selected).exceptionally(error -> {
            context.getSource().sendFailure(Component.literal("Reload failed: " + error.getMessage()));
            return null;
        });
        return 1;
    }

    private static int inspect(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean operator = source.hasPermission(2);
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Run as a player: inspects the held item or the station you look at."));
            return 0;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(6));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK && player.level().getBlockEntity(hit.getBlockPos()) instanceof StationBlockEntity station) {
            inspectStation(source, station, operator);
            return 1;
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            source.sendFailure(Component.literal("Hold an item or look at a station."));
            return 0;
        }
        line(source, Component.literal("Held: ").append(held.getHoverName()).withStyle(ChatFormatting.GOLD));
        if (held.getItem() instanceof MaterialItem material) {
            line(source, kv("stage / colour", material.stage().serializedName() + " / " + material.color().getName()));
        }
        if (held.getItem() instanceof YarnItem) {
            YarnData.Read read = YarnData.read(held);
            line(source, kv("grade", read.supported() ? read.gradeOrStandard().serializedName() : "unsupported (newer version); kept as is"));
        }
        ImportResolver.Resolved imported = ImportResolver.resolve(held, false);
        if (imported != null) {
            line(source, kv("import", imported.entry().stage().serializedName() + " via " + imported.mapping().id() + ": " + imported.status()
                    + (imported.color() != null ? " -> " + imported.color().getName() : "") + String.format(" (#%06X)", imported.rgb())));
        }
        if (held.getItem() instanceof UnfinishedTextileBatchItem) {
            TextileJob job = UnfinishedTextileBatchItem.job(held);
            if (job != null) describeJob(source, "batch", job, operator);
        }
        return 1;
    }

    private static void inspectStation(CommandSourceStack source, StationBlockEntity station, boolean operator) {
        line(source, Component.translatable(station.kind().translationKey()).withStyle(ChatFormatting.GOLD));
        if (station instanceof WashTubBlockEntity tub) {
            line(source, kv("mode / water", (tub.mode() == WashTubBlockEntity.MODE_WASH ? "wash" : "dye") + " / " + tub.tank().getFluidAmount() + " mB"));
            if (tub.job() != null) describeJob(source, "job", tub.job(), operator);
            else line(source, Component.literal("  ").append(tub.plan().blocker != null ? tub.plan().blocker.component() : Component.literal("ready to start")));
        } else if (station instanceof DryingRackBlockEntity rack) {
            line(source, kv("drying rate", rack.rate() / 1000.0 + " (reason " + rack.reason() + ")"));
            for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
                TextileJob job = rack.job(lane);
                if (job != null) describeJob(source, "lane " + lane, job, operator);
                else line(source, kv("lane " + lane, rack.items().getStackInSlot(lane).isEmpty() ? "empty" : rack.items().getStackInSlot(lane).toString()));
            }
        } else if (station instanceof ActiveStationBlockEntity active) {
            String controller = SessionManager.controllerName(active);
            if (controller != null) line(source, kv("in use by", controller));
            if (active.job() != null) describeJob(source, "job", active.job(), operator);
            else line(source, Component.literal("  ").append(active.plan().blocker != null ? active.plan().blocker.component() : Component.literal("ready to start")));
        }
    }

    private static void describeJob(CommandSourceStack source, String label, TextileJob job, boolean operator) {
        if (job.isHeld()) {
            line(source, kv(label, "HELD: " + job.heldReason + " (kept unchanged until support returns)"));
            return;
        }
        line(source, kv(label, job.operation + " " + job.state + ", " + job.units + " unit(s) -> " + job.resultCount + " "
                + ForgeRegistries.ITEMS.getKey(job.resultTemplate.getItem()) + (job.color != null ? " (" + job.color.getName() + ")" : "")
                + ", progress " + job.passiveProgress() / 100 + "%"));
        if (operator) {
            line(source, kv("  ledger", "id " + job.id + ", recipe " + job.recipeId + ", generation " + job.dataGeneration
                    + ", reserved " + job.reserved + ", tool " + job.tool + ", wear " + job.nominalWear + ", water " + job.water
                    + ", starter " + job.starterName + (job.finisherName.isEmpty() ? "" : ", finisher " + job.finisherName)));
        }
    }

    private static int practice(CommandContext<CommandSourceStack> context, int screen) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) return 0;
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenScreenPacket(screen));
        return 1;
    }

    private WoolCommands() {}
}
