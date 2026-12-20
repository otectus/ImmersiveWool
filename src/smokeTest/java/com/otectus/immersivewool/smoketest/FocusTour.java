package com.otectus.immersivewool.smoketest;

import com.otectus.immersivewool.block.StationBlock;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.client.station.ClientWork;
import com.otectus.immersivewool.client.station.FocusKeys;
import com.otectus.immersivewool.client.station.LoomBehavior;
import com.otectus.immersivewool.client.station.StationFocus;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.minigame.HandsOnSpinning;
import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.work.StationLeases;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Live hands-on Focus tour driven cleanly inside ClientSmokeTest:
 * tests all 4 stations in SURVIVAL mode, slack bow + recovery, loom pattern book,
 * mid-weave exit & resumption, keyboard-only Stationary + Hints-Off pass,
 * cramped room camera clearance, dense workshop, and 3rd-person observer pose.
 */
final class FocusTour {
    @FunctionalInterface
    interface StepRegistrar {
        void add(String name, Runnable action, BooleanSupplier done, int minTicks);
    }

    @FunctionalInterface
    interface Screenshotter {
        void grab(Minecraft mc, String name);
    }

    private static BlockPos handBase;
    private static BlockPos crampedLoomPos;
    private static ClientConfig.FocusCameraMode origCameraMode;
    private static boolean origShowFocusHints;
    private static CameraType origCameraType;
    private static int weaveKeyTicks;

    private FocusTour() {}

    static void addSteps(Minecraft mc, java.util.function.Supplier<BlockPos> baseSupplier,
                         Map<String, Object> checks, StepRegistrar step, Screenshotter grab) {
        step.add("focus_stage", () -> {
            origCameraMode = ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC);
            origShowFocusHints = ClientConfig.getBoolean(ClientConfig.SHOW_FOCUS_HINTS, true);
            origCameraType = mc.options.getCameraType();
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            ClientConfig.FOCUS_CAMERA_MODE.set(ClientConfig.FocusCameraMode.CINEMATIC);
            ClientConfig.SHOW_FOCUS_HINTS.set(true);

            IntegratedServer server = mc.getSingleplayerServer();
            BlockPos base = baseSupplier.get();
            handBase = base.offset(14, 0, 0);
            crampedLoomPos = base.offset(24, 0, 2);
            server.execute(() -> {
                var level = server.overworld();
                ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
                player.getInventory().add(new ItemStack(Items.WATER_BUCKET, 2));
                player.getInventory().add(new ItemStack(ModItems.material(Stage.CLEAN, DyeColor.WHITE), 4));
                player.getInventory().add(new ItemStack(Items.CYAN_DYE, 4));
                player.getInventory().add(new ItemStack(ModItems.material(Stage.WET, DyeColor.RED), 3));
                player.getInventory().add(new ItemStack(ModItems.HAND_CARDERS.get()));
                player.getInventory().add(new ItemStack(ModItems.WEAVERS_SHUTTLE.get()));

                BlockState tub = ModBlocks.WASH_TUB.get().defaultBlockState().setValue(StationBlock.FACING, Direction.NORTH);
                BlockState rack = ModBlocks.DRYING_RACK.get().defaultBlockState().setValue(StationBlock.FACING, Direction.NORTH);
                BlockState wheel = ModBlocks.SPINNING_WHEEL.get().defaultBlockState().setValue(StationBlock.FACING, Direction.NORTH);
                BlockState loom = ModBlocks.WEAVERS_LOOM.get().defaultBlockState().setValue(StationBlock.FACING, Direction.NORTH);

                level.setBlockAndUpdate(handBase, tub);
                level.setBlockAndUpdate(handBase.offset(2, 0, 0), rack);
                level.setBlockAndUpdate(handBase.offset(4, 0, 0), wheel);
                level.setBlockAndUpdate(handBase.offset(6, 0, 0), loom);

                // Dense row of varied orientations behind the main bench
                for (int i = 0; i < 4; i++) {
                    Direction d = Direction.from2DDataValue(i);
                    level.setBlockAndUpdate(handBase.offset(i * 2, 0, 4),
                            ModBlocks.SPINNING_WHEEL.get().defaultBlockState().setValue(StationBlock.FACING, d));
                }

                // Cramped 3x3 enclosed oak room with 2-block-high ceiling around a north-facing loom
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -2; dz <= 1; dz++) {
                        level.setBlockAndUpdate(crampedLoomPos.offset(dx, 2, dz), Blocks.OAK_PLANKS.defaultBlockState());
                        if (Math.abs(dx) == 1 || dz == 1) {
                            level.setBlockAndUpdate(crampedLoomPos.offset(dx, 0, dz), Blocks.OAK_PLANKS.defaultBlockState());
                            level.setBlockAndUpdate(crampedLoomPos.offset(dx, 1, dz), Blocks.OAK_PLANKS.defaultBlockState());
                        }
                    }
                }
                level.setBlockAndUpdate(crampedLoomPos, loom);

                player.teleportTo(level, handBase.getX() + 0.5, handBase.getY(), handBase.getZ() - 1.35, 0F, 24F);
            });
        }, () -> handBase != null, 15);

        // 1. Wash Tub: preview dye, dunk, lift & collect
        step.add("focus_tub_enter", () -> focusOn(mc, handBase, "tub"), StationFocus::isActive, 12);
        step.add("focus_tub_preview", () -> {
            if (mc.level.getBlockEntity(handBase) instanceof WashTubBlockEntity tub) {
                ClientWork.send(handBase, tub.instanceId(), WorkAction.TUB_FILL_WATER);
                ClientWork.send(handBase, tub.instanceId(), WorkAction.TUB_INSERT_WOOL);
                ClientWork.send(handBase, tub.instanceId(), WorkAction.TUB_STAGE_DYE);
            }
        }, () -> mc.level.getBlockEntity(handBase) instanceof WashTubBlockEntity t && t.htDyeStaged(), 8);
        step.add("focus_tub_preview_shot", () -> {
            var tub = (WashTubBlockEntity) mc.level.getBlockEntity(handBase);
            checks.put("focus_tub_dye_preview_no_commit", tub != null && tub.htDyeStaged() && tub.view() == null);
            grab.grab(mc, "focus_tub_preview");
            if (tub != null) {
                ClientWork.send(handBase, tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, 0.85f, 0f, 0f, 0f, "");
            }
        }, () -> true, 6);
        step.add("focus_tub_dunk_shot", () -> {
            grab.grab(mc, "focus_tub_dunk");
            if (mc.level.getBlockEntity(handBase) instanceof WashTubBlockEntity tub) {
                for (int i = 0; i < 6; i++) {
                    ClientWork.send(handBase, tub.instanceId(), WorkAction.TUB_SUBMERGE_STEP, 0, 0.90f, 0f, 0f, 0f, "");
                }
            }
        }, () -> mc.level.getBlockEntity(handBase) instanceof WashTubBlockEntity t && t.hasReadyOutputs(), 8);
        step.add("focus_tub_finish", () -> {
            if (mc.level.getBlockEntity(handBase) instanceof WashTubBlockEntity tub) {
                ClientWork.send(handBase, tub.instanceId(), WorkAction.TUB_TAKE_OUTPUT);
            }
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.teleportTo(server.overworld(), handBase.getX() + 2.5, handBase.getY(), handBase.getZ() - 1.35, 0F, 24F);
            });
        }, () -> !StationFocus.isActive(), 8);

        // 2. Drying Rack
        step.add("focus_rack_enter", () -> focusOn(mc, handBase.offset(2, 0, 0), "rack"), StationFocus::isActive, 12);
        step.add("focus_rack_hang", () -> {
            BlockPos rPos = handBase.offset(2, 0, 0);
            if (mc.level.getBlockEntity(rPos) instanceof DryingRackBlockEntity rack) {
                ClientWork.send(rPos, rack.instanceId(), WorkAction.RACK_HANG_LANE, 1);
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(2, 0, 0)) instanceof DryingRackBlockEntity r && !r.clientLane(1).isEmpty(), 8);
        step.add("focus_rack_shot", () -> {
            grab.grab(mc, "focus_rack");
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.teleportTo(server.overworld(), handBase.getX() + 4.5, handBase.getY(), handBase.getZ() - 1.35, 0F, 22F);
            });
        }, () -> !StationFocus.isActive(), 8);

        // 3. Spinning Wheel: Card -> Slack -> Steady -> Finish + Observer Shot
        step.add("focus_wheel_enter", () -> focusOn(mc, handBase.offset(4, 0, 0), "wheel_card"), StationFocus::isActive, 12);
        step.add("focus_wheel_card", () -> {
            BlockPos wPos = handBase.offset(4, 0, 0);
            if (mc.level.getBlockEntity(wPos) instanceof SpinningWheelBlockEntity w) {
                ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_PLACE_RAW);
                ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CARD_STROKE, 0, 0.44f, 0.35f, 0.7f, 0.1f, "");
                ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CARD_STROKE, 0, 0.64f, 0.48f, -0.7f, 0.1f, "");
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(4, 0, 0)) instanceof SpinningWheelBlockEntity w && w.hsActive(), 8);
        step.add("focus_wheel_card_shot", () -> {
            grab.grab(mc, "focus_wheel_card");
            BlockPos wPos = handBase.offset(4, 0, 0);
            if (mc.level.getBlockEntity(wPos) instanceof SpinningWheelBlockEntity w) {
                for (int r = 0; r < 3; r++) {
                    float lz = (4.8f + r * 2.35f) / 16f;
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CARD_STROKE, 0, 0.44f, lz, 0.7f, 0.1f, "");
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CARD_STROKE, 0, 0.66f, lz, -0.7f, 0.1f, "");
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CARD_STROKE, 0, 0.52f, lz, 0.7f, 0.1f, "");
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CARD_STROKE, 0, 0.58f, lz, -0.7f, 0.1f, "");
                }
                ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_ROLL_ROLAG);
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(4, 0, 0)) instanceof SpinningWheelBlockEntity w
                && w.hsStage() >= HandsOnSpinning.STAGE_CATCH_LEADER, 14);
        step.add("focus_wheel_slack", () -> {
            BlockPos wPos = handBase.offset(4, 0, 0);
            if (mc.level.getBlockEntity(wPos) instanceof SpinningWheelBlockEntity w) {
                ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_CATCH_LEADER);
                ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_PUSH_RIM, 620);
                // Excess feed creates visible slack bow loop
                for (int i = 0; i < 6; i++) {
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_DRAW_STEP, 3, 0.04f, 1f, 0f, 0f, "");
                }
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(4, 0, 0)) instanceof SpinningWheelBlockEntity w && w.hsSlack() > 120, 8);
        step.add("focus_wheel_slack_shot", () -> {
            var w = (SpinningWheelBlockEntity) mc.level.getBlockEntity(handBase.offset(4, 0, 0));
            checks.put("focus_wheel_slack_bow_created", w != null && w.hsSlack() > 120);
            grab.grab(mc, "focus_wheel_slack");
            if (w != null) {
                // Ease draw out smoothly so wheel takes up the slack loop
                for (int i = 0; i < 10; i++) {
                    ClientWork.send(handBase.offset(4, 0, 0), w.instanceId(), WorkAction.WHEEL_PUSH_RIM, 420);
                    ClientWork.send(handBase.offset(4, 0, 0), w.instanceId(), WorkAction.WHEEL_DRAW_STEP, 3, 0.50f, 1f, 0f, 0f, "");
                }
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(4, 0, 0)) instanceof SpinningWheelBlockEntity w && w.hsSlack() < 120, 10);
        step.add("focus_wheel_spin_shot", () -> {
            grab.grab(mc, "focus_wheel_spin");
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.teleportTo(server.overworld(), handBase.getX() + 4.95, handBase.getY(), handBase.getZ() - 1.05, 24F, 15F);
            });
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }, () -> true, 8);
        step.add("focus_observer_shot", () -> {
            grab.grab(mc, "focus_observer");
            mc.options.setCameraType(origCameraType);
            BlockPos wPos = handBase.offset(4, 0, 0);
            if (mc.level.getBlockEntity(wPos) instanceof SpinningWheelBlockEntity w) {
                for (int i = 0; i < 70 && !w.hasReadyOutputs(); i++) {
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_PUSH_RIM, 400);
                    ClientWork.send(wPos, w.instanceId(), WorkAction.WHEEL_DRAW_STEP, 5, 0.50f, 1f, 0f, 0f, "");
                }
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(4, 0, 0)) instanceof SpinningWheelBlockEntity w && w.hasReadyOutputs(), 8);
        step.add("focus_wheel_collect", () -> {
            BlockPos wPos = handBase.offset(4, 0, 0);
            if (mc.level.getBlockEntity(wPos) instanceof SpinningWheelBlockEntity w) {
                ClientWork.send(wPos, w.instanceId(), WorkAction.COLLECT_READY);
            }
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.teleportTo(server.overworld(), handBase.getX() + 6.5, handBase.getY(), handBase.getZ() - 1.35, 0F, 20F);
            });
        }, () -> !StationFocus.isActive(), 8);

        // 4. Weaver's Loom: Pattern Book -> Mid-Weave Reload -> Stationary + Hints Off Keyboard Finish
        step.add("focus_loom_enter", () -> focusOn(mc, handBase.offset(6, 0, 0), "loom"), StationFocus::isActive, 12);
        step.add("focus_loom_book", () -> {
            if (mc.screen != null) {
                mc.screen.keyPressed(FocusKeys.BOOK.getKey().getValue(), 0, 0);
            }
        }, () -> StationFocus.behavior() instanceof LoomBehavior lb && lb.isBookOpen(), 6);
        step.add("focus_loom_book_shot", () -> {
            checks.put("focus_loom_book_opened", StationFocus.behavior() instanceof LoomBehavior lb && lb.isBookOpen());
            grab.grab(mc, "focus_loom_book");
            if (mc.screen != null) {
                mc.screen.keyPressed(FocusKeys.BOOK.getKey().getValue(), 0, 0);
            }
            BlockPos lPos = handBase.offset(6, 0, 0);
            if (mc.level.getBlockEntity(lPos) instanceof WeaversLoomBlockEntity loom) {
                ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_SELECT_STYLE, HandsOnWeaving.WeaveStyle.TWILL.ordinal());
                ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_PLACE_SPOOL, 0);
                ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_DRESS_WARP, 0, 1.0f, 0f, 0f, 0f, "");
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(6, 0, 0)) instanceof WeaversLoomBlockEntity l
                && l.hlStage() == HandsOnWeaving.STAGE_WEAVING, 10);
        step.add("focus_loom_mid_weave", () -> {
            BlockPos lPos = handBase.offset(6, 0, 0);
            if (mc.level.getBlockEntity(lPos) instanceof WeaversLoomBlockEntity loom) {
                // Pack 2 complete Twill rows (row 0 already has shed open after dressWarp), then stop a 3rd shuttle pass partway to show the gap
                for (int r = 0; r < 2; r++) {
                    if (r > 0) ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_TOGGLE_SHED);
                    ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE, 1);
                    ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_BEATER_PULL, 0, 1.0f, 0f, 0f, 0f, "");
                }
                ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_TOGGLE_SHED);
                ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_SHUTTLE_MOVE, 0, 0.52f, 0f, 0f, 0f, "");
            }
        }, () -> mc.level.getBlockEntity(handBase.offset(6, 0, 0)) instanceof WeaversLoomBlockEntity l
                && l.hlRowsPacked() >= 2 && l.hlHasLooseWeft(), 10);
        step.add("focus_loom_weave_shot", () -> {
            var l = (WeaversLoomBlockEntity) mc.level.getBlockEntity(handBase.offset(6, 0, 0));
            checks.put("focus_loom_short_gap_visible", l != null && l.hlRowsPacked() >= 2 && l.hlHasLooseWeft() && l.hlShortGap());
            grab.grab(mc, "focus_loom_weave");
            // Leave mid-row cleanly, switch to Stationary + Hints Off, then resume & finish via keyboard keys only
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        }, () -> !StationFocus.isActive(), 8);

        step.add("focus_loom_stationary_reenter", () -> {
            ClientConfig.FOCUS_CAMERA_MODE.set(ClientConfig.FocusCameraMode.STATIONARY);
            ClientConfig.SHOW_FOCUS_HINTS.set(false);
            focusOn(mc, handBase.offset(6, 0, 0), "loom");
        }, () -> StationFocus.isActive() && !StationFocus.overrideCamera(), 10);
        step.add("focus_stationary_hintsoff_shot", () -> {
            var l = (WeaversLoomBlockEntity) mc.level.getBlockEntity(handBase.offset(6, 0, 0));
            checks.put("focus_loom_mid_weave_resumed", l != null && l.hlRowsPacked() >= 2);
            grab.grab(mc, "focus_stationary_hintsoff");
            weaveKeyTicks = 0;
        }, () -> {
            if (!(mc.level.getBlockEntity(handBase.offset(6, 0, 0)) instanceof WeaversLoomBlockEntity l)) return false;
            if (l.hasReadyOutputs() || l.hlStage() == HandsOnWeaving.STAGE_ROLL_UP) return true;
            if (++weaveKeyTicks % 4 == 0 && mc.screen != null) {
                mc.screen.keyPressed(FocusKeys.PRIMARY.getKey().getValue(), 0, 0);
            }
            return false;
        }, 4);
        step.add("focus_loom_collect_and_cramped", () -> {
            BlockPos lPos = handBase.offset(6, 0, 0);
            if (mc.level.getBlockEntity(lPos) instanceof WeaversLoomBlockEntity loom) {
                if (loom.hlStage() == HandsOnWeaving.STAGE_ROLL_UP) {
                    ClientWork.send(lPos, loom.instanceId(), WorkAction.LOOM_ROLL_CLOTH);
                }
                ClientWork.send(lPos, loom.instanceId(), WorkAction.COLLECT_READY);
            }
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);

            ClientConfig.FOCUS_CAMERA_MODE.set(ClientConfig.FocusCameraMode.CINEMATIC);
            ClientConfig.SHOW_FOCUS_HINTS.set(true);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.teleportTo(server.overworld(), crampedLoomPos.getX() + 0.5, crampedLoomPos.getY(), crampedLoomPos.getZ() - 1.1, 0F, 18F);
            });
        }, () -> !StationFocus.isActive(), 10);

        step.add("focus_cramped_enter", () -> focusOn(mc, crampedLoomPos, "loom"), StationFocus::isActive, 12);
        step.add("focus_cramped_shot", () -> {
            checks.put("focus_survival_cyan_wool_crafted", mc.player != null
                    && mc.player.getInventory().countItem(Items.CYAN_WOOL) >= 4);
            checks.put("focus_cramped_clearance_safe", StationFocus.isActive());
            grab.grab(mc, "focus_cramped");
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);

            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.teleportTo(server.overworld(), handBase.getX() + 3.0, handBase.getY() + 1.8, handBase.getZ() - 3.6, 0F, 24F);
            });
        }, () -> !StationFocus.isActive(), 10);

        step.add("focus_dense_shot", () -> {
            grab.grab(mc, "focus_dense");
            // Restore Creative + original configs before ClientSmokeTest checks & restoreSettings
            mc.options.setCameraType(origCameraType);
            ClientConfig.FOCUS_CAMERA_MODE.set(origCameraMode);
            ClientConfig.SHOW_FOCUS_HINTS.set(origShowFocusHints);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.setGameMode(GameType.CREATIVE);
            });
        }, () -> mc.gameMode != null, 8);
    }

    private static void focusOn(Minecraft mc, BlockPos pos, String shot) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            var st = server.overworld().getBlockEntity(pos);
            if (player != null && st instanceof com.otectus.immersivewool.blockentity.StationBlockEntity station) {
                StationLeases.acquire(player, station, shot);
            }
        });
    }
}
