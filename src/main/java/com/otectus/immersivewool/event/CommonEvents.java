package com.otectus.immersivewool.event;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.command.WoolCommands;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.data.WoolDataLoader;
import com.otectus.immersivewool.harvest.HarvestOwnership;
import com.otectus.immersivewool.item.UnfinishedTextileBatchItem;
import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.SyncDataPacket;
import com.otectus.immersivewool.network.packet.SyncSettingsPacket;
import com.otectus.immersivewool.recipe.RecipeIndex;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.work.StationLeases;
import com.otectus.immersivewool.work.WorkNet;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Forge-bus lifecycle: session ticking and sealing, data reload, client sync, string routing and commands. */
@Mod.EventBusSubscriber(modid = ImmersiveWool.MOD_ID)
public final class CommonEvents {
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            SessionManager.tick(event.getServer());
            StationLeases.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onAboutToStart(ServerAboutToStartEvent event) {
        SessionManager.clear();
        StationLeases.clear();
        HarvestOwnership.invalidate();
        EffectiveSettings.invalidateServer();
        RecipeIndex.clear(false);
        StringRecipeRouting.apply(event.getServer());
        HarvestOwnership.Resolution owner = HarvestOwnership.resolution();
        ImmersiveWool.LOGGER.info("Immersive Wool harvest owner: {} ({})", owner.status(), owner.detail());
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        SessionManager.sealAll(event.getServer(), "server_stopping");
        StationLeases.clear();
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        SessionManager.clear();
        StationLeases.clear();
        RecipeIndex.clear(false);
    }

    @SubscribeEvent
    public static void onReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new WoolDataLoader(event.getConditionContext()));
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        RecipeIndex.invalidateTags();
    }

    /** Join (player set) or the end of a data reload (player null, before recipes are sent). */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        MinecraftServer server = event.getPlayerList().getServer();
        if (event.getPlayer() != null) {
            sync(event.getPlayer());
            return;
        }
        SessionManager.sealAll(server, "data_reload");
        StringRecipeRouting.apply(server);
        HarvestOwnership.invalidate();
        EffectiveSettings.invalidateServer();
        for (ServerPlayer player : event.getPlayerList().getPlayers()) sync(player);
    }

    /** After a server config reload: re-apply routing and resend recipes and settings when anything changed. */
    public static void afterSettingsChange(MinecraftServer server, boolean resendRecipes) {
        boolean changed = StringRecipeRouting.apply(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (changed && resendRecipes) player.connection.send(new ClientboundUpdateRecipesPacket(server.getRecipeManager().getRecipes()));
            sync(player);
        }
    }

    private static void sync(ServerPlayer player) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncSettingsPacket(EffectiveSettings.server()));
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncDataPacket(WoolData.server()));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SessionManager.sealPlayer(player, "controller_left");
            StationLeases.release(player, "disconnected");
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SessionManager.sealPlayer(player, "dimension");
            StationLeases.release(player, "dimension_changed");
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SessionManager.sealPlayer(player, "controller_left");
            StationLeases.release(player, "player_died");
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() != null && event.getEntity().isShiftKeyDown()
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof StationBlock) {
            var held = event.getEntity().getItemInHand(event.getHand());
            if (held.isEmpty() || held.getItem() instanceof UnfinishedTextileBatchItem) {
                event.setUseBlock(Event.Result.ALLOW);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level lvl
                && lvl.getBlockEntity(event.getPos()) instanceof StationBlockEntity station
                && event.getPlayer() instanceof ServerPlayer sp
                && StationLeases.isFocusedByOther(sp, station)) {
            event.setCanceled(true);
            WorkNet.sendNotice(sp, event.getPos(), "immersive_wool.notice.station_busy",
                    StationLeases.holderName(lvl, event.getPos()), true);
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        WoolCommands.register(event.getDispatcher());
    }

    private CommonEvents() {}
}
