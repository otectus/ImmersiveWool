package com.otectus.immersivewool.station;

import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.minigame.Craftsmanship;
import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.network.packet.LoomOffersPacket;
import com.otectus.immersivewool.network.packet.StationCommandPacket;
import com.otectus.immersivewool.network.packet.StationEffectPacket;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.recipe.WeavingRecipe;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.registry.ModTags;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.session.SessionResult;
import com.otectus.immersivewool.work.WorkCommandHandler;
import com.otectus.immersivewool.work.WorkNet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Server-authoritative hands-on Weaver's Loom controller. */
public final class LoomStationLogic {
    private LoomStationLogic() {}

    public static void sendOffers(WeaversLoomBlockEntity loom, ServerPlayer player) {
        if (loom == null || player == null || loom.getLevel() == null) return;
        WorkNet.sendLoomOffers(player, buildOffersPacket(loom, player));
    }

    public static LoomOffersPacket buildOffersPacket(WeaversLoomBlockEntity loom, ServerPlayer player) {
        Level lvl = loom.getLevel();
        List<WeavingRecipe> recipes = new ArrayList<>(RecipeIndex.get(lvl).allWeaving());
        recipes.sort(Comparator.comparing(r -> r.getId().toString()));

        List<LoomOffersPacket.Offer> offers = new ArrayList<>(recipes.size());
        int selectedIndex = 0;
        String remembered = loom.lastRecipeId();
        ItemStack firstLoomInput = firstInputStack(loom);

        int fallbackMatchIdx = -1;
        for (int i = 0; i < Math.min(LoomOffersPacket.MAX_OFFERS, recipes.size()); i++) {
            WeavingRecipe r = recipes.get(i);
            ItemStack[] matching = r.ingredient().getItems();
            ItemStack mainIcon = matching.length > 0 ? matching[0].copyWithCount(1) : ItemStack.EMPTY;
            int avail = countAvailable(loom, player, r);
            if (!firstLoomInput.isEmpty() && r.ingredient().test(firstLoomInput) && fallbackMatchIdx < 0) {
                fallbackMatchIdx = i;
            }
            if (!remembered.isEmpty() && remembered.equals(r.getId().toString())) {
                selectedIndex = i;
            }
            offers.add(new LoomOffersPacket.Offer(
                    r.getId().toString(),
                    r.result().copy(),
                    mainIcon,
                    ItemStack.EMPTY,
                    r.inputCount(),
                    0,
                    avail,
                    0
            ));
        }
        if (fallbackMatchIdx >= 0 && (remembered.isEmpty() || !firstLoomInput.isEmpty())) {
            selectedIndex = fallbackMatchIdx;
        }
        return new LoomOffersPacket(
                loom.getBlockPos(),
                loom.instanceId(),
                selectedIndex,
                loom.lastStyle().ordinal(),
                loom.mixGrades(),
                offers
        );
    }

    public static WorkCommandHandler.CommandResult handle(WeaversLoomBlockEntity loom, ServerPlayer player, StationCommandPacket cmd) {
        if (SessionManager.isControlled(loom)) {
            WorkNet.sendNotice(player, loom.getBlockPos(), "notice.immersive_wool.in_use", SessionManager.controllerName(loom), true);
            return WorkCommandHandler.CommandResult.reject("classic_session_active");
        }
        return switch (cmd.action()) {
            case COLLECT_READY -> collectReady(loom, player);
            case PICKUP_UNFINISHED -> packageUnfinished(loom, player);
            case LOOM_SELECT_PATTERN -> selectPattern(loom, player, cmd.strArg());
            case LOOM_SELECT_STYLE -> selectStyle(loom, player, cmd.intArg0());
            case LOOM_PLACE_SPOOL -> placeSpoolsOrStart(loom, player, cmd.intArg0());
            case LOOM_DRESS_WARP -> dressWarp(loom, player, cmd.f0());
            case LOOM_TOGGLE_SHED -> toggleShed(loom, player);
            case LOOM_PICKUP_SHUTTLE -> swapShuttle(loom, player);
            case LOOM_SHUTTLE_MOVE -> moveShuttle(loom, player, cmd.f0(), cmd.intArg0(), cmd.f1() > 0.5f);
            case LOOM_BEATER_PULL -> pullBeater(loom, player, cmd.f0());
            case LOOM_TOGGLE_REPEAT -> toggleRepeat(loom, player, cmd.intArg0());
            case LOOM_ROLL_CLOTH -> rollCloth(loom, player);
            default -> WorkCommandHandler.CommandResult.reject("unsupported_action");
        };
    }

    private static WorkCommandHandler.CommandResult collectReady(WeaversLoomBlockEntity loom, ServerPlayer player) {
        if (loom.collectOutputsToPlayer(player)) {
            playSound(loom, ModSounds.CLOTH_FOLD.get(), 0.6f, 1.04f);
            sendOffers(loom, player);
            return WorkCommandHandler.CommandResult.ok();
        }
        return WorkCommandHandler.CommandResult.reject("no_output");
    }

    private static WorkCommandHandler.CommandResult packageUnfinished(WeaversLoomBlockEntity loom, ServerPlayer player) {
        if (loom.job() == null || loom.job().state == JobState.READY) {
            return WorkCommandHandler.CommandResult.reject("nothing_to_package");
        }
        loom.clearLiveSim();
        loom.handleAction(player, com.otectus.immersivewool.menu.StationAction.PACKAGE);
        sendOffers(loom, player);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult selectPattern(WeaversLoomBlockEntity loom, ServerPlayer player, String recipeId) {
        if (recipeId == null || recipeId.isEmpty() || loom.getLevel() == null) {
            return WorkCommandHandler.CommandResult.reject("empty_recipe");
        }
        WeavingRecipe found = findRecipe(loom.getLevel(), recipeId);
        if (found == null) {
            return WorkCommandHandler.CommandResult.reject("unknown_recipe");
        }
        loom.setLastRecipeId(recipeId);
        if (loom.job() == null) {
            seedMatchingRecipeYarn(loom, player, found);
        }
        loom.syncLiveSimToJob(true);
        sendOffers(loom, player);
        playSound(loom, ModSounds.BOOK_PAGE.get(), 0.45f, 1.12f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult selectStyle(WeaversLoomBlockEntity loom, ServerPlayer player, int styleArg) {
        if (styleArg == -1) {
            if (loom.job() == null) {
                loom.handleAction(player, com.otectus.immersivewool.menu.StationAction.TOGGLE_MIX_GRADES);
            }
            sendOffers(loom, player);
            return WorkCommandHandler.CommandResult.ok();
        }
        HandsOnWeaving.WeaveStyle next = HandsOnWeaving.WeaveStyle.byOrdinal(styleArg);
        loom.setLastStyle(next);
        HandsOnWeaving sim = loom.liveSim();
        if (sim != null) {
            sim.setStyle(next);
            loom.syncLiveSimToJob(true);
        }
        sendOffers(loom, player);
        playSound(loom, ModSounds.WOOD_CLICK.get(), 0.4f, 1.2f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult placeSpoolsOrStart(WeaversLoomBlockEntity loom, ServerPlayer player, int modeArg) {
        if (loom.hasReadyOutputs()) {
            loom.collectOutputsToPlayer(player);
        }
        if (loom.job() != null) {
            HandsOnWeaving sim = loom.ensureLiveSim();
            if (sim != null && sim.stage() == HandsOnWeaving.STAGE_SEAT_SPOOLS) {
                sim.seatSpools(loom.hasSecondaryColorInInputs());
                loom.syncLiveSimToJob(true);
                playSound(loom, ModSounds.WOOD_CLICK.get(), 0.55f, 1.05f);
            }
            return WorkCommandHandler.CommandResult.ok();
        }

        var inv = loom.inventory();
        if (inv.getStackInSlot(Slots.LOOM_TOOL).isEmpty()) {
            seedShuttleFromPlayer(player, inv);
        }
        if (firstInputStack(loom).isEmpty()) {
            WeavingRecipe remembered = findRecipe(loom.getLevel(), loom.lastRecipeId());
            if (remembered != null) {
                seedMatchingRecipeYarn(loom, player, remembered);
            }
            if (firstInputStack(loom).isEmpty()) {
                seedAnyYarnFromPlayer(loom, player);
            }
        }

        JobPlan plan = loom.plan();
        if (!plan.ready()) {
            if (plan.blocker != null) {
                WorkNet.sendNotice(player, loom.getBlockPos(), plan.blocker.key(), "", true);
            } else {
                WorkNet.sendNotice(player, loom.getBlockPos(), "immersive_wool.notice.need_yarn", "", true);
            }
            sendOffers(loom, player);
            return WorkCommandHandler.CommandResult.reject("not_ready");
        }

        if (plan.recipe != null) {
            loom.setLastRecipeId(plan.recipe.getId().toString());
        }

        if (!plan.operation.active()) {
            Notice ref = loom.start(player);
            if (ref != null) {
                WorkNet.sendNotice(player, loom.getBlockPos(), ref.key(), "", true);
                return WorkCommandHandler.CommandResult.reject("start_failed");
            }
            sendOffers(loom, player);
            return WorkCommandHandler.CommandResult.ok();
        }

        int yarnScore = estimateYarnScore(loom, plan);
        HandsOnWeaving sim = new HandsOnWeaving(loom.lastStyle(), plan.units, yarnScore);
        sim.seatSpools(loom.hasSecondaryColorInInputs());
        Notice ref = loom.reserveHandsOn(player, plan, sim.saveState());
        if (ref != null) {
            WorkNet.sendNotice(player, loom.getBlockPos(), ref.key(), "", true);
            return WorkCommandHandler.CommandResult.reject("reserve_failed");
        }
        loom.setLiveSim(sim);
        loom.syncLiveSimToJob(true);
        sendOffers(loom, player);
        playSound(loom, ModSounds.WOOD_CLICK.get(), 0.55f, 1.0f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult dressWarp(WeaversLoomBlockEntity loom, ServerPlayer player, float pullAmount) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null || !loom.job().operation.active()) {
            return WorkCommandHandler.CommandResult.reject("no_job");
        }
        if (sim.stage() == HandsOnWeaving.STAGE_SEAT_SPOOLS) {
            sim.seatSpools(loom.hasSecondaryColorInInputs());
        }
        if (sim.stage() != HandsOnWeaving.STAGE_DRESS_WARP) {
            return WorkCommandHandler.CommandResult.reject("wrong_stage");
        }
        float amt = pullAmount <= 0.05f ? 1.0f : pullAmount;
        sim.dressWarp(amt);
        loom.syncLiveSimToJob(true);
        playSound(loom, ModSounds.FIBER_RUSTLE.get(), 0.65f, 1.1f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult toggleShed(WeaversLoomBlockEntity loom, ServerPlayer player) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null) return WorkCommandHandler.CommandResult.reject("no_job");
        if (!sim.toggleShed()) return WorkCommandHandler.CommandResult.reject("wrong_stage");
        loom.syncLiveSimToJob(true);
        playSound(loom, ModSounds.WOOD_CLICK.get(), 0.45f, sim.shedOpen() ? 1.18f : 0.88f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult swapShuttle(WeaversLoomBlockEntity loom, ServerPlayer player) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null) return WorkCommandHandler.CommandResult.reject("no_job");
        sim.swapShuttle();
        loom.syncLiveSimToJob(true);
        playSound(loom, ModSounds.WOOD_CLICK.get(), 0.5f, 1.25f);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult moveShuttle(WeaversLoomBlockEntity loom, ServerPlayer player,
                                                               float targetNorm, int throwFlag, boolean completingStroke) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null) return WorkCommandHandler.CommandResult.reject("no_job");
        if (sim.stage() != HandsOnWeaving.STAGE_WEAVING) return WorkCommandHandler.CommandResult.reject("wrong_stage");

        boolean wasOpen = sim.shedOpen();
        float prevPos = sim.shuttleNorm();
        boolean ok = throwFlag == 1 ? sim.throwShuttleAcross() : sim.moveShuttle(targetNorm, completingStroke);
        if (!ok) {
            if (!wasOpen) {
                WorkNet.sendNotice(player, loom.getBlockPos(), "immersive_wool.notice.open_shed_first", "", false);
            }
            return WorkCommandHandler.CommandResult.reject("shed_closed");
        }
        loom.syncLiveSimToJob(true);
        if (Math.abs(sim.shuttleNorm() - prevPos) > 0.45f) {
            playSound(loom, ModSounds.SHUTTLE_PASS.get(), 0.55f, 0.96f + (sim.packedRows() % 2) * 0.08f);
        }
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult pullBeater(WeaversLoomBlockEntity loom, ServerPlayer player, float pullAmount) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null) return WorkCommandHandler.CommandResult.reject("no_job");
        if (sim.stage() != HandsOnWeaving.STAGE_WEAVING) return WorkCommandHandler.CommandResult.reject("wrong_stage");

        int prevRows = sim.packedRows();
        float pull = pullAmount <= 0.05f ? 1.0f : pullAmount;
        if (!sim.pullBeater(pull)) {
            loom.syncLiveSimToJob(true);
            if (sim.hasShortPassGap()) {
                WorkNet.sendNotice(player, loom.getBlockPos(), "immersive_wool.notice.short_shuttle_pass", "", true);
            }
            return WorkCommandHandler.CommandResult.reject("cannot_pack");
        }
        if (sim.packedRows() > prevRows) {
            playSound(loom, ModSounds.BEATER_PACK.get(), 0.68f, 0.95f);
            if (loom.getLevel() instanceof ServerLevel srv) {
                WorkNet.broadcastEffect(srv, loom.getBlockPos(), StationEffectPacket.EffectKind.SHUTTLE_SPARK,
                        false, mainColorRgb(loom), 0.5f, (float) LoomGeometry.BEATER_Y, (float) LoomGeometry.BEATER_FRONT_Z, 4);
            }
            if (sim.needsAccentSwap()) {
                WorkNet.sendNotice(player, loom.getBlockPos(), "immersive_wool.notice.swap_accent_shuttle", "", false);
            }
        }
        loom.syncLiveSimToJob(true);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult toggleRepeat(WeaversLoomBlockEntity loom, ServerPlayer player, int flag) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null) return WorkCommandHandler.CommandResult.reject("no_job");
        boolean next = flag >= 0 ? (flag != 0) : !sim.repeatActive();
        if (!sim.setRepeat(next) && next) {
            WorkNet.sendNotice(player, loom.getBlockPos(), "immersive_wool.notice.pack_one_row_for_repeat", "", false);
            loom.syncLiveSimToJob(true);
            return WorkCommandHandler.CommandResult.reject("repeat_unavailable");
        }
        loom.syncLiveSimToJob(true);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static WorkCommandHandler.CommandResult rollCloth(WeaversLoomBlockEntity loom, ServerPlayer player) {
        HandsOnWeaving sim = loom.ensureLiveSim();
        if (sim == null || loom.job() == null) return WorkCommandHandler.CommandResult.reject("no_job");
        if (!sim.rollCloth()) {
            return WorkCommandHandler.CommandResult.reject("not_ready_to_roll");
        }
        SessionResult res = loom.completeActive(player, sim.finalScore(), sim.saveState());
        loom.clearLiveSim();
        playSound(loom, ModSounds.CLOTH_FOLD.get(), 0.72f, 0.96f);
        if (res != null) {
            int total = res.baseOutput() + res.bonusOutput();
            WorkNet.sendNotice(player, loom.getBlockPos(), "immersive_wool.notice.cloth_woven",
                    total + (res.bonusOutput() > 0 ? " (+" + res.bonusOutput() + ")" : ""), false);
        }
        sendOffers(loom, player);
        return WorkCommandHandler.CommandResult.ok();
    }

    private static int estimateYarnScore(WeaversLoomBlockEntity loom, JobPlan plan) {
        if (plan.units <= 0) return 7000;
        long sum = 0;
        int total = 0;
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            ItemStack s = loom.inventory().getStackInSlot(Slots.LOOM_INPUT_FIRST + i);
            if (!s.isEmpty() && plan.recipe != null && plan.recipe.ingredient().test(s)) {
                int gScore = com.otectus.immersivewool.material.YarnData.read(s).gradeOrStandard().representativeScore();
                sum += (long) gScore * s.getCount();
                total += s.getCount();
            }
        }
        return total > 0 ? (int) (sum / total) : 7000;
    }

    private static int countAvailable(WeaversLoomBlockEntity loom, ServerPlayer player, WeavingRecipe recipe) {
        int count = 0;
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            ItemStack st = loom.inventory().getStackInSlot(Slots.LOOM_INPUT_FIRST + i);
            if (!st.isEmpty() && recipe.ingredient().test(st)) count += st.getCount();
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (!st.isEmpty() && recipe.ingredient().test(st)) count += st.getCount();
        }
        return count;
    }

    private static ItemStack firstInputStack(WeaversLoomBlockEntity loom) {
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            ItemStack s = loom.inventory().getStackInSlot(Slots.LOOM_INPUT_FIRST + i);
            if (!s.isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }

    @Nullable
    private static WeavingRecipe findRecipe(@Nullable Level lvl, String id) {
        if (lvl == null || id == null || id.isEmpty()) return null;
        for (WeavingRecipe r : RecipeIndex.get(lvl).allWeaving()) {
            if (id.equals(r.getId().toString())) return r;
        }
        return null;
    }

    private static void seedMatchingRecipeYarn(WeaversLoomBlockEntity loom, ServerPlayer player, WeavingRecipe recipe) {
        var inv = loom.inventory();
        int moved = 0;
        int want = recipe.inputCount() * Math.min(4, Math.max(1, recipe.maxBatchUnits()));
        Inventory pinv = player.getInventory();
        for (int s = 0; s < Slots.LOOM_INPUTS && moved < want; s++) {
            int slot = Slots.LOOM_INPUT_FIRST + s;
            if (!inv.getStackInSlot(slot).isEmpty()) continue;
            for (int i = 0; i < pinv.getContainerSize() && moved < want; i++) {
                ItemStack pStack = pinv.getItem(i);
                if (!pStack.isEmpty() && recipe.ingredient().test(pStack)) {
                    int take = Math.min(pStack.getCount(), Math.min(pStack.getMaxStackSize(), want - moved));
                    inv.setStackInSlot(slot, pStack.split(take));
                    moved += take;
                    break;
                }
            }
        }
    }

    private static void seedAnyYarnFromPlayer(WeaversLoomBlockEntity loom, ServerPlayer player) {
        Level lvl = loom.getLevel();
        if (lvl == null) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && RecipeIndex.get(lvl).weaving(held.getItem()) != null) {
                loom.inventory().setStackInSlot(Slots.LOOM_INPUT_FIRST, held.split(Math.min(16, held.getCount())));
                return;
            }
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (!st.isEmpty() && RecipeIndex.get(lvl).weaving(st.getItem()) != null) {
                loom.inventory().setStackInSlot(Slots.LOOM_INPUT_FIRST, st.split(Math.min(16, st.getCount())));
                return;
            }
        }
    }

    private static boolean seedShuttleFromPlayer(ServerPlayer player, net.minecraftforge.items.IItemHandlerModifiable inv) {
        ItemStack main = player.getMainHandItem();
        if (main.is(ModTags.WEAVING_TOOLS)) {
            inv.setStackInSlot(Slots.LOOM_TOOL, main.split(1));
            return true;
        }
        ItemStack off = player.getOffhandItem();
        if (off.is(ModTags.WEAVING_TOOLS)) {
            inv.setStackInSlot(Slots.LOOM_TOOL, off.split(1));
            return true;
        }
        Inventory pinv = player.getInventory();
        for (int i = 0; i < pinv.getContainerSize(); i++) {
            ItemStack st = pinv.getItem(i);
            if (st.is(ModTags.WEAVING_TOOLS)) {
                inv.setStackInSlot(Slots.LOOM_TOOL, st.split(1));
                return true;
            }
        }
        return false;
    }

    public static int mainColorRgb(WeaversLoomBlockEntity loom) {
        TextileJob job = loom.job();
        if (job != null && job.color != null) return WheelStationLogic.colorRgb(job.color);
        ItemStack first = firstInputStack(loom);
        if (first.getItem() instanceof MaterialItem m) return WheelStationLogic.colorRgb(m.color());
        return 0xECE5D8;
    }

    public static int accentColorRgb(WeaversLoomBlockEntity loom) {
        DyeColor main = loom.job() != null ? loom.job().color : null;
        for (int i = 0; i < Slots.LOOM_INPUTS; i++) {
            ItemStack s = loom.inventory().getStackInSlot(Slots.LOOM_INPUT_FIRST + i);
            if (s.getItem() instanceof MaterialItem m && (main == null || m.color() != main)) {
                return WheelStationLogic.colorRgb(m.color());
            }
        }
        int base = mainColorRgb(loom);
        int r = Math.min(255, ((base >> 16) & 0xFF) + 32);
        int g = Math.min(255, ((base >> 8) & 0xFF) + 28);
        int b = Math.min(255, (base & 0xFF) + 22);
        return (r << 16) | (g << 8) | b;
    }

    private static void playSound(WeaversLoomBlockEntity loom, net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        if (loom.getLevel() instanceof ServerLevel srv) {
            BlockPos pos = loom.getBlockPos();
            srv.playSound(null, pos, sound, SoundSource.BLOCKS, vol, pitch);
        }
    }
}
