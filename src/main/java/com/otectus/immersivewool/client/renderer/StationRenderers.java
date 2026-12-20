package com.otectus.immersivewool.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.JobView;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.client.animation.MechanicalAnimationState;
import com.otectus.immersivewool.client.screen.Panels;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.item.MaterialItem;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Restrained block-entity rendering for station contents and motion: a floating bundle and a water line in the tub,
 * up to three bundles per rack lane (dark and heavy while wet, pale and loose when dry), a turning wheel and strand,
 * and warp threads with growing cloth on the loom. Movement derives from synchronized work state, not a local clock;
 * reduced motion holds or snaps each moving part while retaining the same readable state.
 */
public final class StationRenderers {
    private static final Map<WashTubBlockEntity, MechanicalAnimationState.Follower> TUB_MOTION = new WeakHashMap<>();
    private static final Map<SpinningWheelBlockEntity, MechanicalAnimationState.Rotor> WHEEL_MOTION = new WeakHashMap<>();
    private static final Map<WeaversLoomBlockEntity, LoomMotion> LOOM_MOTION = new WeakHashMap<>();

    private static final class LoomMotion {
        final MechanicalAnimationState.Follower cloth = new MechanicalAnimationState.Follower();
        final MechanicalAnimationState.Follower step = new MechanicalAnimationState.Follower();
    }

    static boolean motion() {
        return !ClientConfig.REDUCED_MOTION.get();
    }

    static void face(PoseStack pose, BlockState state) {
        Direction facing = state.hasProperty(StationBlock.FACING) ? state.getValue(StationBlock.FACING) : Direction.NORTH;
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180));
        pose.translate(-0.5, 0, -0.5);
    }

    static int rgb(DyeColor color) {
        return Panels.dyeRgb(color);
    }

    static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }

    static double animationTime(net.minecraft.world.level.block.entity.BlockEntity station, float partialTick) {
        return station.getLevel() == null ? partialTick : station.getLevel().getGameTime() + partialTick;
    }

    static float tubProgress(WashTubBlockEntity tub, JobView view, float partialTick) {
        float target = view == null ? 0 : clamp(view.progressPermille() / 1000F);
        double time = animationTime(tub, partialTick);
        MechanicalAnimationState.Follower animation = TUB_MOTION.computeIfAbsent(tub,
                ignored -> new MechanicalAnimationState.Follower());
        if (!motion() || view == null || view.state() != JobState.RUNNING) {
            animation.snap(time, target);
            return target;
        }
        return (float) animation.update(time, target, 0.0125);
    }

    /** Four offset forms leave a scalloped fleece silhouette from the front and above. */
    static void bundle(PoseStack pose, VertexConsumer vc, float x, float y, float z, float width, float height,
                       float depth, int color, int light, int overlay) {
        RenderUtil.box(pose, vc, x - width * 0.52F, y + height * 0.12F, z - depth * 0.42F,
                x - width * 0.06F, y + height * 0.78F, z + depth * 0.42F, color, light, overlay);
        RenderUtil.box(pose, vc, x - width * 0.27F, y, z - depth * 0.50F,
                x + width * 0.25F, y + height * 0.68F, z + depth * 0.48F, color, light, overlay);
        RenderUtil.box(pose, vc, x + width * 0.04F, y + height * 0.10F, z - depth * 0.40F,
                x + width * 0.52F, y + height * 0.82F, z + depth * 0.44F, color, light, overlay);
        RenderUtil.box(pose, vc, x - width * 0.20F, y + height * 0.48F, z - depth * 0.46F,
                x + width * 0.22F, y + height * 1.08F, z + depth * 0.46F, color, light, overlay);
    }

    // ------------------------------------------------------------------------------------------------- Wash Tub

    public static final class WashTub implements BlockEntityRenderer<WashTubBlockEntity> {
        public WashTub(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(WashTubBlockEntity tub, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            face(pose, tub.getBlockState());
            Direction facing = tub.getBlockState().hasProperty(StationBlock.FACING)
                    ? tub.getBlockState().getValue(StationBlock.FACING)
                    : Direction.NORTH;

            var focusBehavior = com.otectus.immersivewool.client.station.TubBehavior.currentIfStation(tub.getBlockPos());
            JobView view = tub.view();
            float progress = tubProgress(tub, view, partialTick);
            float submerge = focusBehavior != null && focusBehavior.isPressing()
                    ? focusBehavior.previewSubmerge() : tub.htSubmergeNorm();

            int water = tub.clientWater();
            float waterLevel = 2.5F / 16F + 6F / 16F * (water / (float) Slots.TUB_CAPACITY_MB);
            if (water > 0) {
                TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation("block/water_still"));
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
                Matrix4f m = pose.last().pose();
                float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
                float min = 2F / 16F, max = 14F / 16F;

                int c = 0x3F76E4;
                if (tub.mode() == WashTubBlockEntity.MODE_DYE || (view != null && view.operation() == Operation.DYEING)) {
                    float mix = tub.htDyeStaged() && view == null ? 0.45F : Math.max(0.35F, progress);
                    int dyeCol = tub.htDyeRgb();
                    int cr = (int) (((c >> 16) & 0xFF) * (1F - mix) + ((dyeCol >> 16) & 0xFF) * mix);
                    int cg = (int) (((c >> 8) & 0xFF) * (1F - mix) + ((dyeCol >> 8) & 0xFF) * mix);
                    int cb = (int) ((c & 0xFF) * (1F - mix) + (dyeCol & 0xFF) * mix);
                    c = (cr << 16) | (cg << 8) | cb;
                }
                float r = ((c >> 16) & 0xFF) / 255F, g = ((c >> 8) & 0xFF) / 255F, b = (c & 0xFF) / 255F;
                vc.vertex(m, min, waterLevel, max).color(r, g, b, 0.82F).uv(u0, v1).overlayCoords(overlay).uv2(light).normal(pose.last().normal(), 0, 1, 0).endVertex();
                vc.vertex(m, max, waterLevel, max).color(r, g, b, 0.82F).uv(u1, v1).overlayCoords(overlay).uv2(light).normal(pose.last().normal(), 0, 1, 0).endVertex();
                vc.vertex(m, max, waterLevel, min).color(r, g, b, 0.82F).uv(u1, v0).overlayCoords(overlay).uv2(light).normal(pose.last().normal(), 0, 1, 0).endVertex();
                vc.vertex(m, min, waterLevel, min).color(r, g, b, 0.82F).uv(u0, v0).overlayCoords(overlay).uv2(light).normal(pose.last().normal(), 0, 1, 0).endVertex();
            }

            // Staged dye pigment cup on front-right rim (visible cost/color preview before dunking)
            if (tub.htDyeStaged()) {
                VertexConsumer pigment = buffers.getBuffer(RenderType.entityCutout(RenderUtil.CLOTH));
                RenderUtil.box(pose, pigment, 13.05F / 16F, 10.6F / 16F, 1.15F / 16F,
                        14.95F / 16F, 11.2F / 16F, 3.05F / 16F, tub.htDyeRgb(), light, overlay);
            }

            ItemStack input = tub.clientInput();
            if (view != null && view.operation() == Operation.DYEING && !view.result().isEmpty()) {
                pose.pushPose();
                float targetY = tub.htDraining() ? 9.8F / 16F : Math.max(3.1F / 16F, waterLevel + 0.025F - submerge * 0.18F);
                float targetX = tub.htDraining() ? 2.4F / 16F : 0.5F;
                float targetZ = tub.htDraining() ? 2.2F / 16F : 0.5F;
                pose.translate(targetX, targetY, targetZ);
                if (motion() && view.state() == JobState.RUNNING) {
                    pose.mulPose(Axis.YP.rotationDegrees(progress * 360F));
                }
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.46F, 0.46F, 0.46F);
                Minecraft.getInstance().getItemRenderer().renderStatic(view.result(), ItemDisplayContext.FIXED, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, tub.getLevel(), 0);
                pose.popPose();
                pose.popPose();
                return;
            }

            DyeColor color = view != null && view.color() != null ? view.color()
                    : input.getItem() instanceof MaterialItem material ? material.color() : null;
            if (color != null || (tub.clientOutput() && !tub.clientOutStack().isEmpty())) {
                if (color == null && tub.clientOutStack().getItem() instanceof MaterialItem outMat) {
                    color = outMat.color();
                }
                if (color != null) {
                    boolean ready = tub.clientOutput() || (view != null && view.state() == JobState.READY);
                    boolean wet = ready || progress >= 0.35F || submerge > 0.25F
                            || input.getItem() instanceof MaterialItem material && material.stage() == Stage.WET;
                    float compression = wet ? (0.72F - submerge * 0.15F) : 1F;
                    int renderColor = rgb(color);
                    if (tub.htDyeStaged() && !ready) {
                        // Subtle preview blend when dye is staged in rim cup before committing
                        float previewBlend = view != null ? progress : 0.25F;
                        int d = tub.htDyeRgb();
                        int rr = (int) (((renderColor >> 16) & 0xFF) * (1F - previewBlend) + ((d >> 16) & 0xFF) * previewBlend);
                        int gg = (int) (((renderColor >> 8) & 0xFF) * (1F - previewBlend) + ((d >> 8) & 0xFF) * previewBlend);
                        int bb = (int) ((renderColor & 0xFF) * (1F - previewBlend) + (d & 0xFF) * previewBlend);
                        renderColor = (rr << 16) | (gg << 8) | bb;
                    }
                    VertexConsumer fiber = buffers.getBuffer(RenderType.entityCutout(
                            wet ? RenderUtil.FIBER_WET : RenderUtil.FIBER_RAW));
                    float bx = ready && tub.htDraining() ? 2.4F / 16F : 0.5F;
                    float bz = ready && tub.htDraining() ? 2.2F / 16F : 0.5F;
                    float base = ready && tub.htDraining() ? 9.8F / 16F
                            : (ready ? 8.35F / 16F : Math.max(2.9F / 16F, waterLevel + 0.015F - submerge * 0.22F));
                    bundle(pose, fiber, bx, base, bz,
                            (ready && tub.htDraining() ? 3.8F : 5.6F) / 16F,
                            2.4F / 16F * compression,
                            (ready && tub.htDraining() ? 3.6F : 4.8F) / 16F,
                            Panels.darken(renderColor, wet ? 0.78F : 0.94F), light, overlay);

                    if (focusBehavior != null && (focusBehavior.isPressing() || submerge > 0.08F)) {
                        var worldHand = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                tub.getBlockPos(), facing, bx, base + 0.14, bz);
                        var worldSup = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                tub.getBlockPos(), facing, 0.28, 0.62, 0.16);
                        float handYaw = facing.toYRot() + 180F;
                        WorkHands.queueContact(worldHand, handYaw, 65F, 8F, true, light);
                        WorkHands.queueContact(worldSup, handYaw, 55F, -8F, false, light);
                    }
                }
            } else if (!input.isEmpty()) {
                pose.pushPose();
                pose.translate(0.5, waterLevel + 0.04F - submerge * 0.16F, 0.5);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(0.45F, 0.45F, 0.45F);
                Minecraft.getInstance().getItemRenderer().renderStatic(input, ItemDisplayContext.FIXED, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, tub.getLevel(), 0);
                pose.popPose();
            } else if (tub.clientOutput()) {
                VertexConsumer twine = buffers.getBuffer(RenderType.entityCutout(RenderUtil.TWINE));
                RenderUtil.box(pose, twine, 1.8F / 16F, 10.1F / 16F, 1.4F / 16F,
                        3.5F / 16F, 10.7F / 16F, 3.0F / 16F, 0xD7B46A, light, overlay);
            }
            pose.popPose();
        }
    }

    // ---------------------------------------------------------------------------------------------- Drying Rack

    public static final class DryingRack implements BlockEntityRenderer<DryingRackBlockEntity> {
        public DryingRack(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(DryingRackBlockEntity rack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            face(pose, rack.getBlockState());
            Direction facing = rack.getBlockState().hasProperty(StationBlock.FACING)
                    ? rack.getBlockState().getValue(StationBlock.FACING)
                    : Direction.NORTH;
            var focusBehavior = com.otectus.immersivewool.client.station.RackBehavior.currentIfStation(rack.getBlockPos());

            for (int lane = 0; lane < Slots.RACK_LANES; lane++) {
                float barY = (13.5F - lane * 3.5F) / 16F;
                JobView view = rack.view(lane);
                ItemStack contents = rack.clientLane(lane);
                int color;
                int count;
                float wetness;
                if (view != null && view.color() != null) {
                    color = rgb(view.color());
                    count = view.units();
                    wetness = view.state() == JobState.READY ? 0 : 1F - view.progressPermille() / 1000F;
                } else if (contents.getItem() instanceof MaterialItem material) {
                    color = rgb(material.color());
                    count = contents.getCount();
                    wetness = material.stage() == Stage.WET ? 1F : 0F;
                } else {
                    continue;
                }
                int bundles = count <= 5 ? 1 : count <= 10 ? 2 : 3;
                int shade = Panels.darken(color, 0.72F + 0.28F * (1F - wetness));
                float hang = 1.4F / 16F + wetness * 0.6F / 16F;
                float puff = 0.9F / 16F + (1F - wetness) * 0.5F / 16F;
                VertexConsumer fiber = buffers.getBuffer(RenderType.entityCutout(
                        wetness > 0.45F ? RenderUtil.FIBER_WET : RenderUtil.FIBER_CLEAN));
                for (int b = 0; b < bundles; b++) {
                    float cx = (4F + b * 4F) / 16F;
                    float progress = 1F - wetness;
                    float settle = motion()
                            ? (float) Math.sin(progress * Math.PI * 2 + lane * 0.7 + b) * 0.018F : 0;
                    bundle(pose, fiber, cx + settle, barY - hang - puff * 0.75F, 7F / 16F,
                            puff * 1.62F, hang + puff * 0.35F, (2.2F + progress * 0.6F) / 16F,
                            shade, light, overlay);
                }
            }

            if (focusBehavior != null) {
                int sel = focusBehavior.selectedLane();
                double barY = com.otectus.immersivewool.station.RackGeometry.LANE_BAR_Y[sel];
                var worldMain = com.otectus.immersivewool.station.StationFrame.localToWorld(
                        rack.getBlockPos(), facing, 0.52, barY - 0.04, 0.36);
                var worldSup = com.otectus.immersivewool.station.StationFrame.localToWorld(
                        rack.getBlockPos(), facing, 0.34, Math.max(0.25, barY - 0.08), 0.36);
                float handYaw = facing.toYRot() + 180F;
                WorkHands.queueContact(worldMain, handYaw, 45F, 4F, true, light);
                WorkHands.queueContact(worldSup, handYaw, 50F, -6F, false, light);
            }

            pose.popPose();
        }
    }

    // ------------------------------------------------------------------------------------------- Spinning Wheel

    public static final class SpinningWheel implements BlockEntityRenderer<SpinningWheelBlockEntity> {
        public SpinningWheel(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(SpinningWheelBlockEntity wheel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            face(pose, wheel.getBlockState());
            Direction facing = wheel.getBlockState().hasProperty(StationBlock.FACING)
                    ? wheel.getBlockState().getValue(StationBlock.FACING)
                    : Direction.NORTH;

            VertexConsumer wood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
            JobView view = wheel.view();
            int[] visual = wheel.sessionVisual();
            boolean hs = wheel.hsActive();

            float carding = visual.length >= 5 && visual[0] == 0 ? clamp(visual[4] / 10000F) : 0;
            float spun = hs ? wheel.hsBobbinFill()
                    : (visual.length >= 7 && visual[0] == 0 ? clamp(visual[6] / 10000F) : 0);
            if (!hs && view != null && !view.operation().active()) spun = clamp(view.progressPermille() / 1000F);

            boolean spinning = view != null && view.state() == JobState.RUNNING
                    && visual.length >= 2 && visual[0] == 0 && visual[1] == 1;
            boolean passiveTurning = view != null && view.state() == JobState.RUNNING && !view.operation().active();

            float angle;
            if (hs) {
                float extra = motion() ? (wheel.hsSpeed() / 6.0F) * partialTick : 0F;
                angle = (wheel.hsAngleTenthDeg() / 10.0F + extra) % 360.0F;
            } else {
                long workSample = spinning && visual.length >= 8 ? visual[7]
                        : passiveTurning && view != null ? view.progressPermille() : 0;
                angle = (float) WHEEL_MOTION.computeIfAbsent(wheel, ignored -> new MechanicalAnimationState.Rotor())
                        .update(animationTime(wheel, partialTick), workSample, spinning || passiveTurning, passiveTurning,
                                spinning ? 20.0 : 12.0, !motion());
            }

            // Drive wheel rim, spokes, hub and dark counterbalance lashing
            pose.pushPose();
            pose.translate(5F / 16F, 9F / 16F, 11.5F / 16F);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            float rimRadius = 4.62F / 16F;
            float rimHalfLength = 1.83F / 16F;
            float rimHalfWidth = 0.40F / 16F;
            for (int segment = 0; segment < 8; segment++) {
                pose.pushPose();
                pose.mulPose(Axis.ZP.rotationDegrees(segment * 45F));
                RenderUtil.box(pose, wood, -rimHalfLength, rimRadius - rimHalfWidth, -0.5F / 16F,
                        rimHalfLength, rimRadius + rimHalfWidth, 0.5F / 16F, 0xB28751, light, overlay);
                pose.popPose();
            }
            for (int s = 0; s < 4; s++) {
                pose.pushPose();
                pose.mulPose(Axis.ZP.rotationDegrees(s * 45F));
                RenderUtil.box(pose, wood, -0.25F / 16F, -4.6F / 16F, -0.25F / 16F,
                        0.25F / 16F, 4.6F / 16F, 0.25F / 16F, 0xB28751, light, overlay);
                pose.popPose();
            }
            RenderUtil.box(pose, wood, -0.78F / 16F, -0.78F / 16F, -0.72F / 16F,
                    0.78F / 16F, 0.78F / 16F, 0.72F / 16F, 0x9A6B3E, light, overlay);
            VertexConsumer darkWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD_DARK));
            RenderUtil.box(pose, darkWood, -0.62F / 16F, 4.05F / 16F, -0.61F / 16F,
                    0.62F / 16F, 4.82F / 16F, 0.61F / 16F, 0x78502F, light, overlay);
            pose.popPose();

            // Treadle and pitman linkage
            float radians = (float) Math.toRadians(angle);
            float treadleAngle = 4F + (float) Math.sin(radians) * 7F;
            pose.pushPose();
            pose.translate(9F / 16F, 1.15F / 16F, 3F / 16F);
            pose.mulPose(Axis.XP.rotationDegrees(treadleAngle));
            VertexConsumer treadleWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
            RenderUtil.box(pose, treadleWood, -2F / 16F, -0.5F / 16F, -2.5F / 16F,
                    2F / 16F, 0.5F / 16F, 0, 0xA97943, light, overlay);
            pose.popPose();
            float crankX = (5F + (float) Math.sin(radians) * 3.55F) / 16F;
            float crankY = (9F - (float) Math.cos(radians) * 3.55F) / 16F;
            float treadleY = (1.15F + (float) Math.sin(Math.toRadians(treadleAngle)) * 2.2F) / 16F;
            VertexConsumer linkageWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD_DARK));
            RenderUtil.beam(pose, linkageWood, 9F / 16F, treadleY, 0.75F / 16F,
                    crankX, crankY, 11.15F / 16F, 0.16F / 16F, 0x6E492E, light, overlay);
            RenderUtil.box(pose, linkageWood, crankX - 0.32F / 16F, crankY - 0.32F / 16F, 10.85F / 16F,
                    crankX + 0.32F / 16F, crankY + 0.32F / 16F, 11.55F / 16F,
                    0x6E492E, light, overlay);

            // Carding pad timber inlay & hand carders
            var focusBehavior = com.otectus.immersivewool.client.station.WheelBehavior.currentIfStation(wheel.getBlockPos());
            int stage = wheel.hsStage();
            if (wheel.hsHasCarders() || hs || !wheel.clientTool().isEmpty()) {
                VertexConsumer padWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD_DARK));
                RenderUtil.box(pose, padWood, 3.6F / 16F, 2.02F / 16F, 3.6F / 16F,
                        13.6F / 16F, 2.16F / 16F, 12.2F / 16F, 0x7A5434, light, overlay);

                boolean activelyCarding = hs && stage <= com.otectus.immersivewool.minigame.HandsOnSpinning.STAGE_ROLAG_READY
                        && wheel.hsCardersHeld();
                if (!activelyCarding) {
                    VertexConsumer restCarder = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
                    RenderUtil.box(pose, restCarder, 1.3F / 16F, 2.05F / 16F, 1.6F / 16F,
                            3.6F / 16F, 2.48F / 16F, 3.8F / 16F, 0xA87642, light, overlay);
                    RenderUtil.box(pose, restCarder, 2.1F / 16F, 2.48F / 16F, 1.8F / 16F,
                            3.0F / 16F, 2.85F / 16F, 3.5F / 16F, 0x8D5E34, light, overlay);
                } else {
                    var cpos = focusBehavior != null ? focusBehavior.localCardCursor()
                            : new net.minecraft.world.phys.Vec3(0.54, 0.155, 0.50);
                    float sweepOff = focusBehavior != null && focusBehavior.isCardStroking() ? 0.015F : 0F;
                    VertexConsumer activeCarder = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
                    float cx = (float) cpos.x;
                    float cz = (float) cpos.z;
                    RenderUtil.box(pose, activeCarder, cx - 0.085F, 0.17F + sweepOff, cz - 0.065F,
                            cx + 0.085F, 0.205F + sweepOff, cz + 0.065F, 0xB8854C, light, overlay);
                    RenderUtil.box(pose, activeCarder, cx + 0.055F, 0.205F + sweepOff, cz - 0.025F,
                            cx + 0.15F, 0.24F + sweepOff, cz + 0.025F, 0x8B5D32, light, overlay);
                    if (focusBehavior != null) {
                        var worldWork = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                wheel.getBlockPos(), facing, cx + 0.12, 0.25, cz);
                        var worldSupport = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                wheel.getBlockPos(), facing, 0.28, 0.21, 0.45);
                        float handYaw = facing.toYRot() + 180F;
                        WorkHands.queueContact(worldWork, handYaw, 48F, -8F, true, light);
                        WorkHands.queueContact(worldSupport, handYaw, 54F, 12F, false, light);
                    }
                }
            }

            DyeColor color = view != null ? view.color()
                    : (wheel.clientInput().getItem() instanceof MaterialItem m ? m.color() : null);
            int fleece = hs ? wheel.hsColor() : (color != null ? rgb(color) : 0);

            if (hs && stage <= com.otectus.immersivewool.minigame.HandsOnSpinning.STAGE_ROLAG_READY) {
                // 3x4 fleece clumps visibly flattening and combing into aligned rolag bands
                VertexConsumer fiber = buffers.getBuffer(RenderType.entityCutout(RenderUtil.FIBER_CLEAN));
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 4; c++) {
                        int idx = r * 4 + c;
                        float align = wheel.hsClump(idx) / 1000.0F;
                        var pt = com.otectus.immersivewool.station.WheelGeometry.clumpLocalPos(r, c);
                        float h = (0.62F - align * 0.34F) / 16F;
                        float w = (1.35F + align * 0.65F) / 16F;
                        float d = (1.25F - align * 0.35F) / 16F;
                        int clumpColor = Panels.darken(fleece, 0.85F + 0.15F * align);
                        RenderUtil.box(pose, fiber, (float) pt.x - w * 0.5F, 2.18F / 16F, (float) pt.z - d * 0.5F,
                                (float) pt.x + w * 0.5F, 2.18F / 16F + h, (float) pt.z + d * 0.5F,
                                clumpColor, light, overlay);
                    }
                }
            } else if (!hs && color != null && (view == null || view.operation().active())) {
                // Pre-carding waiting tufts on carding pad
                VertexConsumer fiber = buffers.getBuffer(RenderType.entityCutout(RenderUtil.FIBER_CLEAN));
                for (int r = 0; r < 2; r++) {
                    for (int c = 0; c < 3; c++) {
                        var pt = com.otectus.immersivewool.station.WheelGeometry.clumpLocalPos(r, c);
                        bundle(pose, fiber, (float) pt.x, 2.18F / 16F, (float) pt.z,
                                1.5F / 16F, 0.9F / 16F, 1.4F / 16F,
                                Panels.darken(fleece, 0.92F), light, overlay);
                    }
                }
            }

            // Distaff cone + bobbin fill + continuous drafting strand
            boolean showSpindleFiber = hs
                    ? stage >= com.otectus.immersivewool.minigame.HandsOnSpinning.STAGE_CATCH_LEADER
                    : color != null;
            if (showSpindleFiber && fleece != 0) {
                float distaffRatio = hs ? wheel.hsDistaffFill() : (1F - Math.max(carding * 0.35F, spun * 0.78F));
                if (distaffRatio > 0.02F) {
                    VertexConsumer fiber = buffers.getBuffer(RenderType.entityCutout(RenderUtil.FIBER_CLEAN));
                    float scaleW = (1.4F + distaffRatio * 1.6F) / 16F;
                    float scaleH = (1.5F + distaffRatio * 1.8F) / 16F;
                    bundle(pose, fiber, 12.5F / 16F, (10.2F + (1F - distaffRatio) * 1.4F) / 16F, 5.0F / 16F,
                            scaleW, scaleH, scaleW, Panels.darken(fleece, 0.97F), light, overlay);
                }

                if (hs && stage >= com.otectus.immersivewool.minigame.HandsOnSpinning.STAGE_CATCH_LEADER) {
                    VertexConsumer yarn = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                    float drawNorm = focusBehavior != null && focusBehavior.isDraftingHeld()
                            ? focusBehavior.desiredDrawNorm() : wheel.hsDrawNorm();
                    float slackNorm = wheel.hsSlack() / 1000F;
                    float strainNorm = wheel.hsStrain() / 1000F;

                    var orifice = com.otectus.immersivewool.station.WheelGeometry.ORIFICE_POS;
                    var exit = com.otectus.immersivewool.station.WheelGeometry.FIBER_EXIT_POS;
                    var hand = com.otectus.immersivewool.station.WheelGeometry.handPosForDraw(drawNorm, slackNorm);

                    if (wheel.hsSlipped()) {
                        // Dangling severed end at orifice
                        float sway = motion() ? (float) Math.sin(animationTime(wheel, partialTick) * 0.25) * 0.015F : 0F;
                        RenderUtil.beam(pose, yarn, (float) orifice.x, (float) orifice.y, (float) orifice.z,
                                (float) orifice.x + sway, (float) orifice.y - 0.14F, (float) orifice.z - 0.03F,
                                0.16F / 16F, fleece, light, overlay);
                    } else if (stage == com.otectus.immersivewool.minigame.HandsOnSpinning.STAGE_SPINNING) {
                        int threadColor = strainNorm > 0.58F ? Panels.darken(0xF6C36A, 0.98F) : fleece;
                        float strandRad = Math.max(0.065F / 16F, (0.14F - strainNorm * 0.07F) / 16F);
                        // Segmented bowed/strained spun thread between orifice and drafting hand
                        int segs = 6;
                        double prevX = orifice.x, prevY = orifice.y, prevZ = orifice.z;
                        for (int s = 1; s <= segs; s++) {
                            float t = s / (float) segs;
                            double nx = orifice.x + (hand.x - orifice.x) * t;
                            double ny = orifice.y + (hand.y - orifice.y) * t - slackNorm * 0.14 * Math.sin(Math.PI * t);
                            double nz = orifice.z + (hand.z - orifice.z) * t;
                            RenderUtil.beam(pose, yarn, (float) prevX, (float) prevY, (float) prevZ,
                                    (float) nx, (float) ny, (float) nz, strandRad, threadColor, light, overlay);
                            prevX = nx;
                            prevY = ny;
                            prevZ = nz;
                        }
                        // Loose unspun rolag triangle from distaff supply into drafting fingers
                        RenderUtil.beam(pose, yarn, (float) hand.x, (float) hand.y, (float) hand.z,
                                (float) exit.x, (float) exit.y, (float) exit.z,
                                (0.18F + distaffRatio * 0.12F) / 16F, Panels.darken(fleece, 0.90F), light, overlay);

                        // Traveling twist junction point between hand and orifice
                        float twistT = wheel.hsTwist() / 1000F;
                        float twx = (float) (hand.x + (orifice.x - hand.x) * twistT);
                        float twy = (float) (hand.y + (orifice.y - hand.y) * twistT
                                - slackNorm * 0.14F * Math.sin(Math.PI * (1F - twistT)));
                        float twz = (float) (hand.z + (orifice.z - hand.z) * twistT);
                        RenderUtil.box(pose, yarn, twx - 0.014F, twy - 0.014F, twz - 0.014F,
                                twx + 0.014F, twy + 0.014F, twz + 0.014F, 0xFFF4E6, light, overlay);

                        if (focusBehavior != null) {
                            var worldHand = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                    wheel.getBlockPos(), facing, hand);
                            var worldSupport = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                    wheel.getBlockPos(), facing, orifice.x + 0.12, orifice.y - 0.02, orifice.z - 0.05);
                            float handYaw = facing.toYRot() + 180F;
                            WorkHands.queueContact(worldHand, handYaw, 62F, 12F, true, light);
                            WorkHands.queueContact(worldSupport, handYaw, 55F, -10F, false, light);
                        }
                    }
                } else if (!hs && view != null && view.state() == JobState.RUNNING) {
                    float sag = 0;
                    if (visual.length >= 6 && visual[0] == 0 && visual[1] == 1) {
                        int deviation = visual[2] - visual[3];
                        if (deviation < -visual[5]) sag = Math.min(1.5F, (-deviation - visual[5]) / 2000F) / 16F;
                    }
                    VertexConsumer yarn = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                    RenderUtil.box(pose, yarn, 6F / 16, 11.6F / 16 - sag, 5.1F / 16,
                            11.35F / 16, 11.88F / 16 - sag, 5.4F / 16, fleece, light, overlay);
                }

                if (spun > 0.01F) {
                    VertexConsumer yarn = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                    float radius = (0.36F + spun * 0.78F) / 16F;
                    RenderUtil.box(pose, yarn, 6.5F / 16F - radius, 10.65F / 16F, 4.55F / 16F,
                            6.5F / 16F + radius, 11.9F / 16F, 5.45F / 16F, fleece, light, overlay);
                }
            }

            // Completed finished yarn skein resting visibly on the wheel bench when waiting pickup
            if (wheel.hsHasOutput() && !wheel.clientOutput().isEmpty()) {
                ItemStack out = wheel.clientOutput();
                int outColor = out.getItem() instanceof MaterialItem m ? rgb(m.color()) : (fleece != 0 ? fleece : 0xEAE4D6);
                VertexConsumer yarnOut = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                RenderUtil.box(pose, yarnOut, 6.0F / 16F, 2.08F / 16F, 1.5F / 16F,
                        9.6F / 16F, 3.35F / 16F, 4.0F / 16F, outColor, light, overlay);
            }

            pose.popPose();
        }
    }

    // ----------------------------------------------------------------------------------------------- Weaver's Loom

    public static final class WeaversLoom implements BlockEntityRenderer<WeaversLoomBlockEntity> {
        public WeaversLoom(BlockEntityRendererProvider.Context context) {
        }

        @Override
        public void render(WeaversLoomBlockEntity loom, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            face(pose, loom.getBlockState());
            Direction facing = loom.getBlockState().hasProperty(StationBlock.FACING)
                    ? loom.getBlockState().getValue(StationBlock.FACING)
                    : Direction.NORTH;

            var focusBehavior = com.otectus.immersivewool.client.station.LoomBehavior.currentIfStation(loom.getBlockPos());

            // Physical pattern book on front-left ledge
            VertexConsumer bookWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD_DARK));
            float bookLift = focusBehavior != null && focusBehavior.isBookOpen() ? 0.35F / 16F : 0F;
            RenderUtil.box(pose, bookWood, 0.35F / 16F, 9.2F / 16F, 4.45F / 16F,
                    2.05F / 16F, (9.65F + bookLift) / 16F, 6.05F / 16F, 0x5B3A24, light, overlay);
            VertexConsumer clothPaper = buffers.getBuffer(RenderType.entityCutout(RenderUtil.CLOTH));
            RenderUtil.box(pose, clothPaper, 0.48F / 16F, 9.65F / 16F, 4.6F / 16F,
                    1.92F / 16F, (9.85F + bookLift) / 16F, 5.9F / 16F, 0xEDE2CA, light, overlay);

            JobView view = loom.view();
            ItemStack yarn = loom.clientYarn();
            boolean hs = loom.hlActive();
            int[] visual = loom.sessionVisual();
            boolean legacyRunning = !hs && view != null && view.state() == JobState.RUNNING;

            DyeColor color = view != null && view.color() != null ? view.color()
                    : (yarn.getItem() instanceof MaterialItem m ? m.color()
                    : (yarn.is(net.minecraft.world.item.Items.STRING) ? DyeColor.WHITE : null));
            int mainColor = hs ? loom.hlMainColor() : (color != null ? rgb(color) : 0);
            int accentColor = hs ? loom.hlAccentColor() : mainColor;

            // Main & optional accent yarn spools on top pegs
            if (mainColor != 0) {
                VertexConsumer spoolTex = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                RenderUtil.box(pose, spoolTex, 0.45F / 16F, 13.0F / 16F, 4.75F / 16F,
                        1.75F / 16F, 14.35F / 16F, 5.85F / 16F, mainColor, light, overlay);
                if (hs && accentColor != mainColor) {
                    RenderUtil.box(pose, spoolTex, 14.25F / 16F, 13.0F / 16F, 4.75F / 16F,
                            15.55F / 16F, 14.35F / 16F, 5.85F / 16F, accentColor, light, overlay);
                }
            }

            // Compute dynamic heddle lift, beater pull, and cloth state
            boolean shedOpen = hs ? loom.hlShedOpen() : legacyRunning;
            float heddleLift = shedOpen ? 1.15F / 16F : 0F;
            float beaterPull = 0F;
            if (hs) {
                beaterPull = focusBehavior != null && focusBehavior.isPullingBeater()
                        ? focusBehavior.previewBeaterPull() : loom.hlBeaterNorm();
            } else if (legacyRunning && visual.length >= 13 && visual[0] == 1) {
                LoomMotion animation = LOOM_MOTION.computeIfAbsent(loom, ignored -> new LoomMotion());
                double time = animationTime(loom, partialTick);
                float step = (float) animation.step.update(time, visual[1], 1.25);
                float tick = step % Math.max(1, visual[5]);
                int packIdeal = visual[9];
                beaterPull = clamp(clamp((tick - (packIdeal - 6)) / 6F) - clamp((tick - (packIdeal + 3)) / 6F));
            }
            float beaterZ = (9.1F - beaterPull * 2.5F) / 16F;

            // Animated heddle harness bar
            VertexConsumer frameDark = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD_DARK));
            RenderUtil.box(pose, frameDark, 2.0F / 16F, 10.0F / 16F + heddleLift, 8.2F / 16F,
                    14.0F / 16F, 10.75F / 16F + heddleLift, 8.8F / 16F, 0x6F4A2D, light, overlay);

            // Animated beater reed bar + comb slats
            VertexConsumer beaterWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
            RenderUtil.box(pose, beaterWood, 2.0F / 16F, 6.0F / 16F, beaterZ,
                    14.0F / 16F, 6.85F / 16F, beaterZ + 0.65F / 16F, 0x9C6E40, light, overlay);

            // Warp threads (slack until dressed, then parting cleanly when shed is open)
            if (mainColor != 0) {
                VertexConsumer yarnTex = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                int dark = Panels.darken(mainColor, 0.78F);
                float tension = hs ? (loom.hlStage() >= com.otectus.immersivewool.minigame.HandsOnWeaving.STAGE_WEAVING
                        ? 1.0F : loom.hlWarp() / 1000F) : 1.0F;
                int styleOrd = hs ? loom.hlStyle() : 0;

                for (int i = 0; i < 12; i++) {
                    float x = (2.5F + i) / 16F;
                    boolean lifted;
                    if (styleOrd == 1) {
                        lifted = ((i + (hs ? loom.hlRowsPacked() : 0)) % 3) == 0;
                    } else if (styleOrd == 2) {
                        int v = Math.abs((i % 6) - 3);
                        lifted = ((v + (hs ? loom.hlRowsPacked() : 0)) % 2) == 0;
                    } else {
                        lifted = (i % 2) == ((hs ? loom.hlRowsPacked() : 0) % 2);
                    }
                    float zPart = shedOpen ? (lifted ? -0.45F / 16F : 0.45F / 16F) : 0F;
                    float sag = (1F - tension) * 0.4F / 16F;
                    RenderUtil.box(pose, yarnTex, x, 3.0F / 16F, 7.82F / 16F + zPart + sag,
                            x + 0.20F / 16F, 14.0F / 16F, 8.05F / 16F + zPart + sag,
                            i % 2 == 0 ? mainColor : dark, light, overlay);
                }

                // Packed woven cloth + progressive cloth roll on cloth beam
                float cloth = 0F;
                int rowsTotal = Math.max(1, loom.hlRowsTotal());
                int rowsPacked = loom.hlRowsPacked();
                if (hs) {
                    cloth = clamp(rowsPacked / (float) rowsTotal);
                } else if (view != null) {
                    if (view.state() == JobState.RUNNING && visual.length >= 5 && visual[0] == 1) {
                        cloth = clamp(visual[2] / (float) Math.max(1, visual.length >= 7 ? visual[6] : 6));
                    } else if (view.state() == JobState.RUNNING) {
                        cloth = view.progressPermille() / 1000F;
                    } else if (view.state() == JobState.SEALED || view.state() == JobState.READY) {
                        cloth = view.state() == JobState.READY ? 1F : 0.5F;
                    }
                }

                LoomMotion animation = LOOM_MOTION.computeIfAbsent(loom, ignored -> new LoomMotion());
                double time = animationTime(loom, partialTick);
                if (motion() && (hs || (view != null && view.state() == JobState.RUNNING)) && cloth > 0) {
                    cloth = (float) animation.cloth.update(time, cloth, 0.025);
                } else {
                    animation.cloth.snap(time, cloth);
                }

                if (cloth > 0F) {
                    VertexConsumer weave = buffers.getBuffer(RenderType.entityCutout(RenderUtil.CLOTH));
                    if (hs && rowsPacked > 0) {
                        float rowH = 5.4F / Math.max(4, rowsTotal) / 16F;
                        for (int r = 0; r < rowsPacked; r++) {
                            float y0 = 3.0F / 16F + r * rowH;
                            int rCol = loom.hlRowIsAccent(r) ? accentColor : mainColor;
                            RenderUtil.box(pose, weave, 2.3F / 16F, y0, 7.64F / 16F,
                                    13.9F / 16F, y0 + rowH - 0.04F / 16F, 8.20F / 16F, rCol, light, overlay);
                        }
                        // Roll growth around lower cloth_beam
                        float rollPad = (0.35F + 0.55F * cloth) / 16F;
                        RenderUtil.box(pose, weave, 2.2F / 16F, 1.45F / 16F - rollPad * 0.5F, 6.8F / 16F - rollPad * 0.5F,
                                13.8F / 16F, 3.05F / 16F + rollPad * 0.5F, 9.2F / 16F + rollPad * 0.5F, mainColor, light, overlay);
                    } else {
                        RenderUtil.box(pose, weave, 2.3F / 16F, 3.0F / 16F, 7.68F / 16F,
                                13.9F / 16F, (3.0F + 6.4F * cloth) / 16F, 8.18F / 16F, mainColor, light, overlay);
                    }
                }

                // Active shuttle & loose weft before beater packing
                boolean showShuttle = (hs && loom.hlStage() == com.otectus.immersivewool.minigame.HandsOnWeaving.STAGE_WEAVING)
                        || (hs && loom.hlHasShuttleTool());
                if (showShuttle) {
                    float travel = hs
                            ? (focusBehavior != null && focusBehavior.isDraggingShuttle()
                            ? focusBehavior.previewShuttleNorm() : loom.hlShuttleNorm())
                            : 0F;
                    float sx = (float) (com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_LEFT_X
                            + travel * (com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_RIGHT_X
                            - com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_LEFT_X));
                    float sy = (float) com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_Y;
                    float sz = (float) com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_Z;

                    if (hs && loom.hlHasLooseWeft()) {
                        float minX = (float) (com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_LEFT_X
                                + loom.hlRowMinNorm() * (com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_RIGHT_X
                                - com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_LEFT_X));
                        float maxX = (float) (com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_LEFT_X
                                + loom.hlRowMaxNorm() * (com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_RIGHT_X
                                - com.otectus.immersivewool.station.LoomGeometry.SHUTTLE_LEFT_X));
                        float fellY = 3.0F / 16F + Math.max(0, rowsPacked) * (5.4F / Math.max(4, rowsTotal) / 16F) + 0.45F / 16F;
                        int weftColor = loom.hlUsingAccent() ? accentColor : mainColor;
                        VertexConsumer weftTex = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                        // Loose bowed weft line visibly shows partial-row gaps before beater compresses it
                        RenderUtil.beam(pose, weftTex, minX, fellY, sz, (minX + maxX) * 0.5F, fellY + 0.35F / 16F, sz - 0.15F / 16F,
                                0.16F / 16F, weftColor, light, overlay);
                        RenderUtil.beam(pose, weftTex, (minX + maxX) * 0.5F, fellY + 0.35F / 16F, sz - 0.15F / 16F, maxX, fellY, sz,
                                0.16F / 16F, weftColor, light, overlay);
                    }

                    VertexConsumer shuttleWood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
                    RenderUtil.box(pose, shuttleWood, sx - 1.15F / 16F, sy - 0.32F / 16F, sz - 0.58F / 16F,
                            sx + 1.15F / 16F, sy + 0.32F / 16F, sz + 0.58F / 16F, 0xA97943, light, overlay);
                    VertexConsumer quillYarn = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                    int quillCol = (hs && loom.hlUsingAccent()) ? accentColor : mainColor;
                    RenderUtil.box(pose, quillYarn, sx - 0.58F / 16F, sy - 0.18F / 16F, sz - 0.36F / 16F,
                            sx + 0.58F / 16F, sy + 0.18F / 16F, sz + 0.36F / 16F, quillCol, light, overlay);

                    if (hs && accentColor != mainColor) {
                        var ap = com.otectus.immersivewool.station.LoomGeometry.ACCENT_SHUTTLE_POS;
                        VertexConsumer sideShuttle = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
                        RenderUtil.box(pose, sideShuttle, (float) ap.x - 0.55F / 16F, (float) ap.y - 0.25F / 16F, (float) ap.z - 0.85F / 16F,
                                (float) ap.x + 0.55F / 16F, (float) ap.y + 0.25F / 16F, (float) ap.z + 0.85F / 16F, 0x926338, light, overlay);
                        VertexConsumer sideQuill = buffers.getBuffer(RenderType.entityCutout(RenderUtil.YARN));
                        int restCol = loom.hlUsingAccent() ? mainColor : accentColor;
                        RenderUtil.box(pose, sideQuill, (float) ap.x - 0.3F / 16F, (float) ap.y - 0.14F / 16F, (float) ap.z - 0.45F / 16F,
                                (float) ap.x + 0.3F / 16F, (float) ap.y + 0.14F / 16F, (float) ap.z + 0.45F / 16F, restCol, light, overlay);
                    }

                    if (focusBehavior != null && loom.hlStage() == com.otectus.immersivewool.minigame.HandsOnWeaving.STAGE_WEAVING) {
                        var localMain = focusBehavior.isPullingBeater()
                                ? new net.minecraft.world.phys.Vec3(0.5, 6.5 / 16.0, beaterZ)
                                : new net.minecraft.world.phys.Vec3(sx, sy, sz);
                        var worldMain = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                loom.getBlockPos(), facing, localMain);
                        var worldSup = com.otectus.immersivewool.station.StationFrame.localToWorld(
                                loom.getBlockPos(), facing, 0.25, 0.48, 0.38);
                        float handYaw = facing.toYRot() + 180F;
                        WorkHands.queueContact(worldMain, handYaw, 60F, 6F, true, light);
                        WorkHands.queueContact(worldSup, handYaw, 55F, -8F, false, light);
                    }
                } else if (legacyRunning && visual.length >= 13 && visual[0] == 1) {
                    LoomMotion animLegacy = LOOM_MOTION.computeIfAbsent(loom, ignored -> new LoomMotion());
                    double legacyTime = animationTime(loom, partialTick);
                    float step = Math.max(0, visual[1]);
                    if (motion() && step > 0) step = (float) animLegacy.step.update(legacyTime, step, 1.25);
                    else animLegacy.step.snap(legacyTime, step);
                    int rowTicks = Math.max(1, visual[5]);
                    int rows = Math.max(1, visual[6]);
                    if (step < rows * rowTicks) {
                        float tick = step % rowTicks;
                        int shuttleOpen = visual[7];
                        int shuttleClose = Math.max(shuttleOpen + 1, visual[8]);
                        int expectedSide = visual[10];
                        int shuttleCredit = visual[11];
                        float travel = shuttleCredit > 0 ? clamp((tick - shuttleOpen) / (float) (shuttleClose - shuttleOpen)) : 0;
                        if (!motion()) travel = travel < 0.5F ? 0 : 1;
                        if (expectedSide != 0) travel = 1F - travel;
                        float sx = (2.8F + travel * 10.4F) / 16F;
                        VertexConsumer wood = buffers.getBuffer(RenderType.entityCutout(RenderUtil.WOOD));
                        RenderUtil.box(pose, wood, sx - 1.25F / 16F, 8.35F / 16F, 7.25F / 16F,
                                sx + 1.25F / 16F, 9.05F / 16F, 8.65F / 16F, 0xA97943, light, overlay);
                    }
                }
            }

            if (loom.hlHasOutput() && !loom.clientOutStack().isEmpty()) {
                VertexConsumer outCloth = buffers.getBuffer(RenderType.entityCutout(RenderUtil.CLOTH));
                int outCol = mainColor != 0 ? mainColor : 0xECE5D8;
                RenderUtil.box(pose, outCloth, 4.2F / 16F, 0.85F / 16F, 3.0F / 16F,
                        11.8F / 16F, 2.25F / 16F, 5.4F / 16F, outCol, light, overlay);
            }

            pose.popPose();
        }
    }

    private StationRenderers() {}
}
