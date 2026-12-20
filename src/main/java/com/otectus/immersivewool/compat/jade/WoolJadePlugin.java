package com.otectus.immersivewool.compat.jade;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.block.DryingRackBlock;
import com.otectus.immersivewool.block.SpinningWheelBlock;
import com.otectus.immersivewool.block.WashTubBlock;
import com.otectus.immersivewool.block.WeaversLoomBlock;
import com.otectus.immersivewool.blockentity.ActiveStationBlockEntity;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.session.SessionManager;
import com.otectus.immersivewool.station.JobPlan;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade overlays (found by annotation; nothing references this class otherwise). The server writes the authoritative
 * station state: job state, colour, quantity, progress, water, controller and the exact blocked or held reason. The
 * client only formats it.
 */
@WailaPlugin
public class WoolJadePlugin implements IWailaPlugin {
    static final ResourceLocation STATION = ImmersiveWool.id("station");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Provider.INSTANCE, StationBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Provider.INSTANCE, WashTubBlock.class);
        registration.registerBlockComponent(Provider.INSTANCE, DryingRackBlock.class);
        registration.registerBlockComponent(Provider.INSTANCE, SpinningWheelBlock.class);
        registration.registerBlockComponent(Provider.INSTANCE, WeaversLoomBlock.class);
    }

    enum Provider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof StationBlockEntity station)) return;
            ListTag lines = new ListTag();
            if (station instanceof WashTubBlockEntity tub) {
                lines.add(line(Component.translatable("jade.immersive_wool.water", tub.tank().getFluidAmount(), Slots.TUB_CAPACITY_MB)));
                lines.add(line(Component.translatable(tub.mode() == WashTubBlockEntity.MODE_WASH ? "jade.immersive_wool.mode_wash" : "jade.immersive_wool.mode_dye")));
                job(lines, tub.job(), null, tub.job() == null ? tub.plan() : null);
            } else if (station instanceof DryingRackBlockEntity rack) {
                lines.add(line(Component.translatable("jade.immersive_wool.rate", String.format("%.2f", rack.rate() / 1000.0))));
                if (rack.reason() == DryingRackBlockEntity.REASON_RAIN) lines.add(line(Component.translatable("notice.immersive_wool.rack.rain", "0").withStyle(ChatFormatting.RED)));
                for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
                    TextileJob job = rack.job(lane);
                    if (job != null) {
                        lines.add(line(Component.translatable("jade.immersive_wool.lane", lane + 1).append(" ").append(describe(job))));
                    } else if (!rack.items().getStackInSlot(lane).isEmpty()) {
                        lines.add(line(Component.translatable("jade.immersive_wool.lane", lane + 1).append(" ")
                                .append(rack.items().getStackInSlot(lane).getCount() + "x ").append(rack.items().getStackInSlot(lane).getHoverName())));
                    }
                }
            } else if (station instanceof ActiveStationBlockEntity active) {
                String controller = SessionManager.controllerName(active);
                if (controller == null || controller.isEmpty()) {
                    String focusHolder = com.otectus.immersivewool.work.StationLeases.holderName(station.getLevel(), station.getBlockPos());
                    if (!focusHolder.isEmpty()) controller = focusHolder;
                }
                if (active instanceof SpinningWheelBlockEntity) lines.add(line(Component.translatable("jade.immersive_wool.wheel")));
                if (active instanceof WeaversLoomBlockEntity) lines.add(line(Component.translatable("jade.immersive_wool.loom")));
                job(lines, active.job(), controller, active.job() == null ? active.plan() : null);
            }
            data.put("IW", lines);
        }

        private static void job(ListTag lines, @Nullable TextileJob job, @Nullable String controller, @Nullable JobPlan plan) {
            if (job != null) lines.add(line(describe(job)));
            if (controller != null) lines.add(line(Component.translatable("notice.immersive_wool.in_use", controller).withStyle(ChatFormatting.YELLOW)));
            if (plan != null && plan.blocker != null) lines.add(line(plan.blocker.component().withStyle(ChatFormatting.GRAY)));
        }

        private static Component describe(TextileJob job) {
            if (job.isHeld()) return Component.translatable("jade.immersive_wool.held", job.heldReason).withStyle(ChatFormatting.RED);
            Component color = job.color == null ? Component.empty() : Component.translatable("color.minecraft." + job.color.getName());
            return Component.translatable("jade.immersive_wool.job", Component.translatable(job.operation.translationKey()),
                    Component.translatable(job.state.translationKey()), job.resultCount, job.resultTemplate.getHoverName(), color,
                    job.operation.active() ? "-" : (job.passiveProgress() / 100) + "%");
        }

        private static net.minecraft.nbt.StringTag line(Component component) {
            return net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(component));
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("IW", Tag.TAG_LIST)) return;
            ListTag lines = data.getList("IW", Tag.TAG_STRING);
            for (int i = 0; i < Math.min(12, lines.size()); i++) {
                Component component = Component.Serializer.fromJson(lines.getString(i));
                if (component != null) tooltip.add(component);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return STATION;
        }
    }
}
