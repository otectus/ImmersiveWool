package com.otectus.immersivewool.client.station;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** Maps active workstation hand gestures into coherent third-person arm poses for observers. */
public final class WorkArmPose {
    public static final int FLAG_ACTIVE = 1;
    public static final int FLAG_LEFT_HANDED = 2;
    public static final int FLAG_TWO_HANDED = 4;

    public record PoseSpec(String zone, int flags, float param0, float param1) {
        public static final PoseSpec IDLE = new PoseSpec("idle", 0, 0f, 0f);
    }

    private WorkArmPose() {}

    public static void applyThirdPerson(Player player, ModelPart rightArm, ModelPart leftArm) {
        if (player == null) return;
        ClientWork.ObserverPose pose = ClientWork.poseForPlayer(player.getUUID());
        if (pose == null || !pose.active()) return;

        boolean leftMain = (pose.poseFlags() & FLAG_LEFT_HANDED) != 0
                || player.getMainArm() == HumanoidArm.LEFT;
        ModelPart main = leftMain ? leftArm : rightArm;
        ModelPart support = leftMain ? rightArm : leftArm;
        float mirror = leftMain ? -1f : 1f;

        float p0 = pose.param0();
        float p1 = pose.param1();
        String zone = pose.zone();

        switch (zone) {
            case "card" -> {
                main.xRot = -0.95f - 0.35f * (float) Math.sin(p0 * Math.PI);
                main.yRot = mirror * (0.18f + 0.28f * (p0 - 0.5f));
                support.xRot = -0.85f;
                support.yRot = -mirror * 0.25f;
            }
            case "spin_wheel" -> {
                main.xRot = -1.20f + 0.45f * p0;
                main.yRot = mirror * 0.12f;
                support.xRot = -0.55f;
                support.yRot = -mirror * 0.15f;
            }
            case "spin_draw" -> {
                main.xRot = -1.05f + 0.22f * p0;
                main.yRot = mirror * (-0.32f + 0.55f * p0);
                main.zRot = mirror * 0.12f;
                support.xRot = -0.92f;
                support.yRot = -mirror * 0.30f;
            }
            case "loom_shuttle" -> {
                float sweep = (p0 - 0.5f) * 0.95f;
                main.xRot = -0.98f;
                main.yRot = -sweep * mirror;
                support.xRot = -0.78f;
                support.yRot = -mirror * 0.28f;
            }
            case "loom_beater" -> {
                float pull = -0.95f - 0.45f * p0;
                main.xRot = pull;
                support.xRot = pull;
                main.yRot = mirror * 0.12f;
                support.yRot = -mirror * 0.12f;
            }
            case "loom_shed" -> {
                main.xRot = -1.35f + 0.25f * p0;
                main.yRot = mirror * 0.08f;
                support.xRot = -0.75f;
            }
            case "tub_submerge" -> {
                float dip = -0.75f - 0.55f * p0;
                main.xRot = dip;
                support.xRot = dip;
                main.yRot = mirror * 0.20f;
                support.yRot = -mirror * 0.20f;
            }
            case "rack_hang" -> {
                main.xRot = -1.45f;
                main.yRot = mirror * 0.10f;
                support.xRot = -1.15f;
                support.yRot = -mirror * 0.12f;
            }
            default -> {
                main.xRot = -0.62f + 0.06f * (float) Math.sin(p1);
                main.yRot = mirror * 0.12f;
                if ((pose.poseFlags() & FLAG_TWO_HANDED) != 0) {
                    support.xRot = -0.60f;
                    support.yRot = -mirror * 0.14f;
                }
            }
        }

        // Gentle subtle wrist roll cleanly aligned
        if (player == Minecraft.getInstance().player && StationFocus.isActive()) {
            main.zRot = mirror * 0.05f;
        }
    }
}
