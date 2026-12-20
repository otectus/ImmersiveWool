package com.otectus.immersivewool.client.renderer;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.otectus.immersivewool.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders rigid vanilla player arms directly anchored to physical station contact points
 * (working hand + supporting hand), honoring left/right handedness and visibility options.
 * Queued during BER pass and flushed cleanly at {@code AFTER_LEVEL} via a dedicated buffer.
 */
public final class WorkHands {
    private static final BufferBuilder HAND_BUILDER = new BufferBuilder(2048);

    public record ArmContact(
            Vec3 worldPos,
            float yawDeg,
            float pitchDeg,
            float rollDeg,
            boolean workingHand,
            boolean mirrorLeftMain,
            int packedLight
    ) {}

    private static final List<ArmContact> QUEUED = new ArrayList<>();

    private WorkHands() {}

    public static void queueContact(Vec3 worldPos, float yawDeg, float pitchDeg, float rollDeg,
                                    boolean workingHand, int packedLight) {
        if (ClientConfig.get(ClientConfig.HAND_VISIBILITY, ClientConfig.HandVisibility.HANDS_AND_TOOLS)
                == ClientConfig.HandVisibility.TOOLS_ONLY) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean leftMain = mc.options.mainHand().get() == HumanoidArm.LEFT;
        QUEUED.add(new ArmContact(worldPos, yawDeg, pitchDeg, rollDeg, workingHand, leftMain, packedLight));
    }

    public static void clearQueue() {
        QUEUED.clear();
    }

    public static void flush(PoseStack levelPose, Vec3 cameraPos) {
        if (QUEUED.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player == null || !mc.options.getCameraType().isFirstPerson()) {
            QUEUED.clear();
            return;
        }
        if (ClientConfig.get(ClientConfig.HAND_VISIBILITY, ClientConfig.HandVisibility.HANDS_AND_TOOLS)
                == ClientConfig.HandVisibility.TOOLS_ONLY) {
            QUEUED.clear();
            return;
        }

        var renderer = mc.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) {
            QUEUED.clear();
            return;
        }

        PlayerModel<AbstractClientPlayer> model = playerRenderer.getModel();
        ResourceLocation skin = playerRenderer.getTextureLocation(player);
        MultiBufferSource.BufferSource buffer = MultiBufferSource.immediate(HAND_BUILDER);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(skin));

        ModelPart rArm = model.rightArm;
        ModelPart rSleeve = model.rightSleeve;
        ModelPart lArm = model.leftArm;
        ModelPart lSleeve = model.leftSleeve;

        PartPose prevRArm = rArm.storePose();
        PartPose prevRSleeve = rSleeve.storePose();
        PartPose prevLArm = lArm.storePose();
        PartPose prevLSleeve = lSleeve.storePose();
        boolean rVis = rArm.visible;
        boolean rsVis = rSleeve.visible;
        boolean lVis = lArm.visible;
        boolean lsVis = lSleeve.visible;

        try {
            for (ArmContact c : QUEUED) {
                boolean useLeft = c.workingHand ? c.mirrorLeftMain : !c.mirrorLeftMain;
                ModelPart arm = useLeft ? lArm : rArm;
                ModelPart sleeve = useLeft ? lSleeve : rSleeve;

                arm.resetPose();
                sleeve.resetPose();
                arm.setPos(0f, 0f, 0f);
                sleeve.setPos(0f, 0f, 0f);
                arm.setRotation(0f, 0f, 0f);
                sleeve.setRotation(0f, 0f, 0f);
                arm.visible = true;
                sleeve.visible = true;

                levelPose.pushPose();
                levelPose.translate(
                        c.worldPos.x - cameraPos.x,
                        c.worldPos.y - cameraPos.y,
                        c.worldPos.z - cameraPos.z
                );
                // Splay forearms outward toward left/right waist so hands never cross or block the lens
                float spreadYaw = useLeft ? 28f : -28f;
                levelPose.mulPose(Axis.YP.rotationDegrees(-c.yawDeg + spreadYaw));
                // Pitch past -90 slopes forearm gently down toward waist (-Z, -Y) with knuckles anchored on worldPos
                levelPose.mulPose(Axis.XP.rotationDegrees(-110f));
                levelPose.mulPose(Axis.ZP.rotationDegrees(c.rollDeg));
                levelPose.scale(-0.54f, -0.54f, 0.54f);
                // Shift model fist center (-1/16, +9.2/16, 0) onto local origin so knuckles sit flush on c.worldPos
                double centerOffsetX = useLeft ? -0.0625 : 0.0625;
                levelPose.translate(centerOffsetX, -0.58, 0.0);

                int light = c.packedLight > 0 ? c.packedLight : LightTexture.FULL_BRIGHT;
                arm.render(levelPose, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 0.94f);
                sleeve.render(levelPose, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 0.94f);
                levelPose.popPose();
            }
            buffer.endBatch();
        } finally {
            rArm.loadPose(prevRArm);
            rSleeve.loadPose(prevRSleeve);
            lArm.loadPose(prevLArm);
            lSleeve.loadPose(prevLSleeve);
            rArm.visible = rVis;
            rSleeve.visible = rsVis;
            lArm.visible = lVis;
            lSleeve.visible = lsVis;
            QUEUED.clear();
        }
    }
}
