package com.otectus.immersivewool.smoketest;

import com.google.gson.GsonBuilder;
import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.blockentity.DryingRackBlockEntity;
import com.otectus.immersivewool.blockentity.SpinningWheelBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.blockentity.WashTubBlockEntity;
import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.client.ClientHooks;
import com.otectus.immersivewool.client.KeyBindings;
import com.otectus.immersivewool.client.screen.AccessibilityScreen;
import com.otectus.immersivewool.client.screen.StationScreen;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.material.YarnData;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import com.otectus.immersivewool.minigame.WeavingSimulation;
import com.otectus.immersivewool.registry.ModBlocks;
import com.otectus.immersivewool.registry.ModItems;
import com.otectus.immersivewool.station.Slots;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Drives a dev client: fresh flat creative world, the four stations staged in a row, every station screen, full
 * spinning and weaving sessions through the real screens (the agent plays like a careful player by setting the same
 * pointer controls a mouse would), and a three-fleece first-bed chain whose actual outputs pass wash -> dry -> spin ->
 * weave and into the vanilla bed recipe. It also covers the guide, accessibility, sealed-session resume, and a
 * high-contrast maximum-scale pass in an 854x480 window. Screenshots go to run/screenshots/smoketest_*.png and checks
 * to smoketest-result.json. This is scripted creative-mode coverage, not a human survival walkthrough.
 */
@Mod.EventBusSubscriber(modid = SmokeTestAgent.MOD_ID, value = Dist.CLIENT)
public final class ClientSmokeTest {
    private static final String OUTPUT = System.getProperty(SmokeTestAgent.OUTPUT_PROPERTY);
    private static final boolean UX_ONLY = "1".equals(System.getenv("IW_SMOKE_UX_ONLY"));
    private static final Map<String, Object> CHECKS = new LinkedHashMap<>();
    private static final List<Step> STEPS = new ArrayList<>();
    private static int titleTicks;
    private static boolean worldRequested;
    private static int worldTicks;
    private static int stepIndex;
    private static int stepTicks;
    private static boolean finished;
    private static BlockPos base;
    private static BlockPos chainBase;
    private static SettingsSnapshot originalSettings;
    private static Screen liveSessionScreen;
    private static Screen capturePreviousScreen;
    private static CameraPose capturePreviousCamera;
    private static CaptureFraming captureFraming;
    private static CameraType capturePreviousPerspective;
    private static boolean capturePreviousHideGui;
    private static int capturedSpinStep = -1;
    private static int capturedWheelProgress = -1;
    private static int capturedWeaveStep = -1;
    private static boolean reducedMotionBeforeCapture;

    /** Everything this test changes outside its disposable world, restored before the client exits. */
    private record SettingsSnapshot(boolean vsync, boolean pauseOnLostFocus, int guiScale, int windowWidth, int windowHeight,
                                    TutorialSteps tutorialStep,
                                    ClientConfig.HoldMode holdMode, boolean singleAction, boolean mouseControls,
                                    double requestedAssist, boolean relaxed, boolean highContrast, double markerScale,
                                    boolean reducedMotion, double stationVolume, double sessionVolume, boolean showHints) {}

    private record Step(String name, Runnable action, BooleanSupplier done, int minTicks) {}

    private record CameraPose(double x, double y, double z, float yRot, float xRot) {}

    private record CaptureFraming(double x, double y, double z, float yRot, float xRot) {}

    /** Releases mouse-look while leaving the rendered world completely unobscured and unpaused. */
    private static final class WorldCaptureScreen extends Screen {
        private WorldCaptureScreen() {
            super(Component.empty());
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    private static void step(String name, Runnable action, int waitTicks) {
        STEPS.add(new Step(name, action, () -> true, waitTicks));
    }

    private static void stepUntil(String name, Runnable action, BooleanSupplier done, int minTicks) {
        STEPS.add(new Step(name, action, done, minTicks));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (OUTPUT == null || finished || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.player == null || mc.level == null) {
                if (mc.screen instanceof TitleScreen && ++titleTicks == 1) {
                    captureSettings(mc);
                    mc.options.enableVsync().set(false);
                    mc.options.pauseOnLostFocus = false;
                    mc.options.guiScale().set(0);
                    ClientConfig.HOLD_MODE.set(ClientConfig.HoldMode.HOLD);
                    ClientConfig.SINGLE_ACTION_WEAVING.set(false);
                    ClientConfig.MOUSE_CONTROLS.set(true);
                    com.otectus.immersivewool.client.session.SessionInput.automationDriven = true;
                    mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                    sizeWindow(mc);
                }
                if (mc.screen instanceof TitleScreen && titleTicks == 40 && !worldRequested) {
                    worldRequested = true;
                    createWorld(mc);
                }
                return;
            }
            if (++worldTicks < 60) return;
            if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
                CHECKS.put("paused_by_focus_loss", true);
                mc.setScreen(null);
            }
            if (STEPS.isEmpty()) script(mc);
            // Screenshot.grab reads the already-rendered framebuffer, so clear these before every possible shot tick.
            mc.getToasts().clear();
            playSession(mc);
            tickHiddenLiveSession(mc);
            if (stepIndex >= STEPS.size()) {
                finish(mc, allPassed(), "script complete");
                return;
            }
            Step current = STEPS.get(stepIndex);
            if (stepTicks == 0) {
                log("step " + current.name());
                current.action().run();
            }
            stepTicks++;
            if (stepTicks >= current.minTicks() && current.done().getAsBoolean()) {
                stepIndex++;
                stepTicks = 0;
            } else if (stepTicks > 2400) {
                CHECKS.put("timeout_" + current.name(), false);
                finish(mc, false, "step timed out: " + current.name());
            }
        } catch (Exception e) {
            ImmersiveWool.LOGGER.error("SMOKETEST failed", e);
            CHECKS.put("agent_exception", e.toString());
            finish(mc, false, "agent exception");
        }
    }

    /** Plays the attached session like a careful player, through the same pointer controls a mouse sets. */
    private static void playSession(Minecraft mc) {
        ClientSession session = ClientSession.current();
        if (session == null || session.ended() || session.countIn() > 0) return;
        if (session.sim() instanceof SpinningSimulation spin) {
            boolean hold = spin.phase() == SpinningSimulation.PHASE_CARDING || spin.tension() < spin.center(spin.spinStep());
            session.input.pointerMain = hold;
        } else if (session.sim() instanceof WeavingSimulation weave) {
            int step = weave.step();
            boolean scored = step < weave.params().scoredTicks();
            int row = weave.rowAt(step);
            int t = weave.tickInRow(step);
            boolean shuttle = scored && t == weave.shuttleIdeal(row);
            boolean pack = scored && t == weave.packIdeal(row);
            if (ClientConfig.SINGLE_ACTION_WEAVING.get()) {
                session.input.pointerWork = shuttle || pack;
                session.input.pointerLeft = session.input.pointerRight = session.input.pointerPack = false;
            } else {
                session.input.pointerWork = false;
                session.input.pointerLeft = shuttle && weave.expectedSide(row) == WeavingSimulation.LEFT;
                session.input.pointerRight = shuttle && weave.expectedSide(row) == WeavingSimulation.RIGHT;
                session.input.pointerPack = pack;
            }
        }
    }

    private static int spinningPhase() {
        ClientSession session = ClientSession.current();
        return session != null && !session.ended() && session.countIn() == 0
                && session.sim() instanceof SpinningSimulation spin ? spin.phase() : -1;
    }

    private static boolean spinningAtLeastHalf() {
        ClientSession session = ClientSession.current();
        return session != null && !session.ended() && session.countIn() == 0
                && session.sim() instanceof SpinningSimulation spin
                && spin.phase() == SpinningSimulation.PHASE_SPINNING
                && spin.spinStep() >= spin.params().spinTicks() / 2;
    }

    /** Records phase/step evidence alongside each visual frame without making pixel-layout assertions. */
    private static void captureSpinFrame(Minecraft mc, String screenshot, String check, int expectedPhase,
                                         boolean requireAdvance) {
        ClientSession session = ClientSession.current();
        boolean active = session != null && !session.ended() && !session.paused() && session.countIn() == 0
                && session.sim() instanceof SpinningSimulation;
        SpinningSimulation spin = active ? (SpinningSimulation) session.sim() : null;
        int step = spin == null ? -1 : spin.step();
        boolean advanced = !requireAdvance || step > capturedSpinStep;
        CHECKS.put(check, active && spin.phase() == expectedPhase && advanced);
        CHECKS.put(check + "_state", spin == null ? "missing" : "step=" + step + ",phase=" + spin.phase()
                + ",card=" + spin.cardWork() + ",spin=" + spin.spinStep()
                + ",reduced=" + ClientConfig.REDUCED_MOTION.get());
        capturedSpinStep = step;
        shot(mc, screenshot);
    }

    private static void hideLiveSessionScreen(Minecraft mc, String check) {
        ClientSession session = ClientSession.current();
        boolean active = mc.screen instanceof StationScreen<?> && session != null && !session.ended()
                && !session.paused() && session.countIn() == 0
                && session.sim() instanceof SpinningSimulation spin
                && spin.phase() == SpinningSimulation.PHASE_SPINNING;
        CHECKS.put(check, active);
        liveSessionScreen = mc.screen;
        beginWorldCapture(mc, base.offset(4, 0, 0));
    }

    /** Station screens normally own session ticking; keep sending the same careful input while the view is hidden. */
    private static void tickHiddenLiveSession(Minecraft mc) {
        if (!(mc.screen instanceof WorldCaptureScreen) || liveSessionScreen == null) return;
        ClientSession session = ClientSession.current();
        if (session != null && !session.ended() && !session.paused()) session.tick();
    }

    private static void beginWorldCapture(Minecraft mc, BlockPos station) {
        capturePreviousScreen = mc.screen;
        capturePreviousCamera = new CameraPose(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                mc.player.getYRot(), mc.player.getXRot());
        capturePreviousPerspective = mc.options.getCameraType();
        capturePreviousHideGui = mc.options.hideGui;
        double x = station.getX() + 1.15;
        double y = station.getY();
        double z = station.getZ() + 2.35;
        double targetX = station.getX() + 0.5;
        double targetY = station.getY() + 0.7;
        double targetZ = station.getZ() + 0.5;
        double dx = targetX - x;
        double dz = targetZ - z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double eyeY = y + mc.player.getEyeHeight();
        float yRot = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float xRot = (float) -Math.toDegrees(Math.atan2(targetY - eyeY, horizontal));
        captureFraming = new CaptureFraming(x, y, z, yRot, xRot);
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setScreen(new WorldCaptureScreen());
        mc.player.setYRot(yRot);
        mc.player.setXRot(xRot);
        IntegratedServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            player.teleportTo(server.overworld(), x, y, z, yRot, xRot);
        });
    }

    private static boolean captureIsFramed(Minecraft mc) {
        CaptureFraming framing = captureFraming;
        if (framing == null || mc.player == null) return false;
        return Math.abs(mc.player.getX() - framing.x()) < 0.2
                && Math.abs(mc.player.getY() - framing.y()) < 0.2
                && Math.abs(mc.player.getZ() - framing.z()) < 0.2
                && angleDistance(mc.player.getYRot(), framing.yRot()) < 2
                && angleDistance(mc.player.getXRot(), framing.xRot()) < 2
                && mc.options.getCameraType() == CameraType.FIRST_PERSON && mc.options.hideGui;
    }

    private static double angleDistance(float actual, float expected) {
        return Math.abs(Math.IEEEremainder(actual - expected, 360));
    }

    private static void endWorldCapture(Minecraft mc) {
        CameraPose camera = capturePreviousCamera;
        if (camera != null) {
            IntegratedServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                player.teleportTo(server.overworld(), camera.x(), camera.y(), camera.z(), camera.yRot(), camera.xRot());
            });
        }
        mc.options.hideGui = capturePreviousHideGui;
        if (capturePreviousPerspective != null) mc.options.setCameraType(capturePreviousPerspective);
        mc.setScreen(capturePreviousScreen);
        capturePreviousScreen = null;
        capturePreviousCamera = null;
        capturePreviousPerspective = null;
        captureFraming = null;
    }

    /** Captures the authoritative in-world wheel while retaining and then restoring its live container screen. */
    private static void captureWorldSpinFrame(Minecraft mc, String screenshot, boolean requireAdvance) {
        ClientSession session = ClientSession.current();
        SpinningWheelBlockEntity wheel = mc.level == null ? null
                : (SpinningWheelBlockEntity) mc.level.getBlockEntity(base.offset(4, 0, 0));
        int[] visual = wheel == null ? new int[0] : wheel.sessionVisual();
        int wheelProgress = visual.length >= 7 && visual[0] == 0 && visual[1] == SpinningSimulation.PHASE_SPINNING
                ? visual[6] : -1;
        boolean active = mc.screen instanceof WorldCaptureScreen && liveSessionScreen instanceof StationScreen<?>
                && session != null && !session.ended() && !session.paused() && session.countIn() == 0
                && session.sim() instanceof SpinningSimulation spin
                && spin.phase() == SpinningSimulation.PHASE_SPINNING && wheelProgress >= 0;
        int step = active ? session.sim().step() : -1;
        boolean advanced = !requireAdvance || step > capturedSpinStep && wheelProgress > capturedWheelProgress;
        boolean framed = captureIsFramed(mc);
        CHECKS.put(screenshot + "_active", active && advanced && framed);
        CHECKS.put(screenshot + "_state", "step=" + step + ",wheel_progress=" + wheelProgress
                + ",active_state=" + active + ",capture_screen=" + (mc.screen instanceof WorldCaptureScreen)
                + ",framed=" + framed);
        capturedSpinStep = step;
        capturedWheelProgress = wheelProgress;
        shot(mc, screenshot);
        endWorldCapture(mc);
        liveSessionScreen = null;
    }

    private static boolean weavingInFinalFold() {
        return weavingAtFoldFraction(0, 1);
    }

    private static boolean weavingAtFoldFraction(int numerator, int denominator) {
        ClientSession session = ClientSession.current();
        return session != null && !session.ended() && session.countIn() == 0
                && session.sim() instanceof WeavingSimulation weave
                && weave.step() >= weave.params().scoredTicks()
                        + weave.params().finishTicks() * numerator / denominator
                && !weave.finished();
    }

    private static void captureWeaveFrame(Minecraft mc, String screenshot, String check, boolean requireAdvance,
                                          boolean finalFold) {
        ClientSession session = ClientSession.current();
        boolean active = session != null && !session.ended() && !session.paused() && session.countIn() == 0
                && session.sim() instanceof WeavingSimulation;
        WeavingSimulation weave = active ? (WeavingSimulation) session.sim() : null;
        int step = weave == null ? -1 : weave.step();
        boolean inFold = weave != null && step >= weave.params().scoredTicks() && !weave.finished();
        boolean advanced = !requireAdvance || step > capturedWeaveStep;
        CHECKS.put(check, active && inFold == finalFold && advanced);
        CHECKS.put(check + "_state", weave == null ? "missing" : "step=" + step + ",row="
                + weave.rowAt(step) + ",tick=" + weave.tickInRow(step) + ",final_fold=" + inFold);
        capturedWeaveStep = step;
        shot(mc, screenshot);
    }

    private static void script(Minecraft mc) {
        step("stage", () -> stage(mc), 60);
        step("small_window", () -> checkSmallWindow(mc), 10);
        if (UX_ONLY) {
            focusedUxScript(mc);
            return;
        }
        step("world", () -> shot(mc, "world_stations"), 10);
        stationCloseup(mc, "tub", 0);
        stationCloseup(mc, "rack", 2);
        stationCloseup(mc, "wheel", 4);
        stationCloseup(mc, "loom", 6);
        stepUntil("chain_wash_real_time", () -> {}, () -> serverSlotIs(mc, chainBase, Slots.TUB_OUT_A,
                ModItems.material(Stage.WET, DyeColor.WHITE), 3), 20);
        step("chain_wash_to_rack", () -> CHECKS.put("scripted_chain_wash_to_dry",
                moveActualOutput(mc, chainBase, Slots.TUB_OUT_A, chainBase.offset(2, 0, 0), 0,
                        ModItems.material(Stage.WET, DyeColor.WHITE), 3)), 20);
        stepUntil("chain_dry_real_time", () -> {}, () -> serverSlotIs(mc, chainBase.offset(2, 0, 0), 0,
                ModItems.material(Stage.CLEAN, DyeColor.WHITE), 3), 80);
        step("chain_dry_to_wheel", () -> CHECKS.put("scripted_chain_dry_to_spin",
                moveActualOutput(mc, chainBase.offset(2, 0, 0), 0, chainBase.offset(4, 0, 0), Slots.WHEEL_INPUT,
                        ModItems.material(Stage.CLEAN, DyeColor.WHITE), 3)), 20);
        step("open_chain_wheel", () -> open(mc, chainBase.offset(4, 0, 0)), 30);
        step("start_chain_spin", () -> click(mc, StationAction.START), 20);
        stepUntil("chain_spin_real_session", () -> {}, () -> ClientSession.current() == null, 20);
        step("chain_spin_result_settle", () -> {}, 10);
        step("chain_spin_result", () -> {
            CHECKS.put("scripted_chain_spun_12_actual_yarn", serverSlotIs(mc, chainBase.offset(4, 0, 0), Slots.WHEEL_OUT_A,
                    ModItems.material(Stage.YARN, DyeColor.WHITE), 12));
            CHECKS.put("chain_spin_next_batch", hasVisibleWidget(mc.screen,
                    Component.translatable("button.immersive_wool.next_batch").getString()));
            shot(mc, "screen_chain_wheel_result");
        }, 10);
        step("close_chain_wheel", () -> mc.player.closeContainer(), 10);
        step("chain_spin_to_loom", () -> CHECKS.put("scripted_chain_spin_to_weave",
                moveActualOutput(mc, chainBase.offset(4, 0, 0), Slots.WHEEL_OUT_A, chainBase.offset(6, 0, 0), Slots.LOOM_INPUT_FIRST,
                        ModItems.material(Stage.YARN, DyeColor.WHITE), 12)), 20);
        step("open_chain_loom", () -> open(mc, chainBase.offset(6, 0, 0)), 30);
        step("start_chain_weave", () -> click(mc, StationAction.START), 20);
        stepUntil("chain_weave_real_session", () -> {}, () -> ClientSession.current() == null, 20);
        step("chain_weave_result_settle", () -> {}, 10);
        step("chain_weave_result", () -> {
            ItemStack wool = serverSlot(mc, chainBase.offset(6, 0, 0), Slots.LOOM_OUT_A);
            CHECKS.put("scripted_chain_woven_bed_wool", wool.is(Items.WHITE_WOOL) && wool.getCount() >= 3);
            CHECKS.put("scripted_chain_vanilla_bed_recipe", vanillaBedAccepts(mc, wool));
            CHECKS.put("chain_weave_next_batch", hasVisibleWidget(mc.screen,
                    Component.translatable("button.immersive_wool.next_batch").getString()));
            shot(mc, "screen_chain_loom_result");
        }, 10);
        step("close_chain_loom", () -> mc.player.closeContainer(), 10);
        step("open_tub", () -> open(mc, base.offset(0, 0, 3)), 30);
        step("tub", () -> validateAndShot(mc, "tub", "screen_tub_dye"), 10);
        step("close_tub", () -> mc.player.closeContainer(), 10);
        step("open_rack", () -> open(mc, base.offset(2, 0, 0)), 30);
        step("rack", () -> validateAndShot(mc, "rack", "screen_rack"), 10);
        step("close_rack", () -> mc.player.closeContainer(), 10);
        step("world_drying", () -> shot(mc, "world_drying"), 10);
        step("open_wheel", () -> open(mc, base.offset(4, 0, 0)), 30);
        step("wheel_plan", () -> validateAndShot(mc, "wheel_plan", "screen_wheel_plan"), 10);
        step("start_spin", () -> click(mc, StationAction.START), 15);
        step("spin_countin", () -> shot(mc, "session_spin_countin"), 60);
        step("spin_carding", () -> captureSpinFrame(mc, "session_spin_carding", "spin_carding_frame_1",
                SpinningSimulation.PHASE_CARDING, false), 3);
        step("spin_carding_later", () -> captureSpinFrame(mc, "session_spin_carding_later", "spin_carding_frame_2",
                SpinningSimulation.PHASE_CARDING, true), 7);
        stepUntil("spin_phase_ready", () -> {}, () -> spinningPhase() == SpinningSimulation.PHASE_SPINNING, 3);
        step("spin_spinning", () -> captureSpinFrame(mc, "session_spin_spinning", "spin_gui_frame_1",
                SpinningSimulation.PHASE_SPINNING, false), 3);
        step("spin_spinning_later", () -> captureSpinFrame(mc, "session_spin_spinning_later", "spin_gui_frame_2",
                SpinningSimulation.PHASE_SPINNING, true), 7);
        step("spin_reduced_motion_on", () -> {
            reducedMotionBeforeCapture = ClientConfig.REDUCED_MOTION.get();
            ClientConfig.REDUCED_MOTION.set(true);
        }, 3);
        step("spin_reduced_motion", () -> captureSpinFrame(mc, "session_spin_reduced_motion",
                "spin_reduced_motion_active", SpinningSimulation.PHASE_SPINNING, false), 3);
        step("spin_reduced_motion_later", () -> captureSpinFrame(mc, "session_spin_reduced_motion_later",
                "spin_reduced_motion_frame_2", SpinningSimulation.PHASE_SPINNING, true), 7);
        step("spin_reduced_motion_restore", () -> {
            ClientConfig.REDUCED_MOTION.set(reducedMotionBeforeCapture);
            CHECKS.put("spin_reduced_motion_restored",
                    ClientConfig.REDUCED_MOTION.get() == reducedMotionBeforeCapture);
        }, 3);
        step("spin_world_hide_1", () -> hideLiveSessionScreen(mc, "spin_world_session_active_1"), 3);
        step("spin_world_frame_1", () -> captureWorldSpinFrame(mc, "world_wheel_spinning_1", false), 12);
        step("spin_world_hide_2", () -> hideLiveSessionScreen(mc, "spin_world_session_active_2"), 3);
        step("spin_world_frame_2", () -> captureWorldSpinFrame(mc, "world_wheel_spinning_2", true), 17);
        step("spin_world_hide_3", () -> hideLiveSessionScreen(mc, "spin_world_session_active_3"), 3);
        step("spin_world_frame_3", () -> captureWorldSpinFrame(mc, "world_wheel_spinning_3", true), 5);
        step("seal_spin", () -> mc.player.closeContainer(), 30);
        step("reopen_sealed_spin", () -> open(mc, base.offset(4, 0, 0)), 30);
        step("sealed_spin", () -> {
            CHECKS.put("spin_sealed_session_stopped", ClientSession.current() == null);
            CHECKS.put("sealed_resume_button", hasVisibleWidget(mc.screen, Component.translatable("button.immersive_wool.resume").getString()));
            validateAndShot(mc, "wheel_sealed", "screen_wheel_sealed_resume");
        }, 10);
        step("resume_spin", () -> click(mc, StationAction.RESUME), 20);
        step("resume_countin", () -> shot(mc, "session_spin_resume_countin"), 30);
        stepUntil("spin_mid_bobbin_ready", () -> {}, ClientSmokeTest::spinningAtLeastHalf, 0);
        step("spin_mid_bobbin", () -> captureSpinFrame(mc, "session_spin_mid_bobbin", "spin_mid_bobbin_active",
                SpinningSimulation.PHASE_SPINNING, false), 7);
        stepUntil("spin_finish", () -> {}, () -> ClientSession.current() == null, 20);
        step("spin_result_settle", () -> {}, 10);
        step("spin_result", () -> {
            shot(mc, "screen_wheel_result");
            ItemStack out = serverSlot(mc, base.offset(4, 0, 0), Slots.WHEEL_OUT_A);
            CHECKS.put("spun_12_yarn", out.getCount() == 12);
            CHECKS.put("spun_grade", YarnData.read(out).gradeOrStandard().serializedName());
            CHECKS.put("spin_next_batch", hasVisibleWidget(mc.screen,
                    Component.translatable("button.immersive_wool.next_batch").getString()));
        }, 10);
        step("close_wheel", () -> mc.player.closeContainer(), 10);
        step("open_loom", () -> open(mc, base.offset(6, 0, 0)), 30);
        step("loom_plan", () -> validateAndShot(mc, "loom_plan", "screen_loom_plan"), 10);
        step("start_weave", () -> click(mc, StationAction.START), 140);
        step("weave_rows", () -> captureWeaveFrame(mc, "session_weave_rows", "weave_rows_frame_1",
                false, false), 3);
        step("weave_rows_later", () -> captureWeaveFrame(mc, "session_weave_rows_later", "weave_rows_frame_2",
                true, false), 7);
        stepUntil("weave_final_fold_ready", () -> {}, () -> weavingInFinalFold(), 0);
        step("weave_final_fold", () -> captureWeaveFrame(mc, "session_weave_final_fold", "weave_final_fold_frame_1",
                false, true), 3);
        stepUntil("weave_final_fold_60_ready", () -> {}, () -> weavingAtFoldFraction(3, 5), 0);
        step("weave_final_fold_later", () -> captureWeaveFrame(mc, "session_weave_final_fold_later",
                "weave_final_fold_frame_2", true, true), 3);
        stepUntil("weave_final_fold_80_ready", () -> {}, () -> weavingAtFoldFraction(4, 5), 0);
        step("weave_final_fold_near_end", () -> captureWeaveFrame(mc, "session_weave_final_fold_near_end",
                "weave_final_fold_frame_3", true, true), 3);
        stepUntil("weave_finish", () -> {}, () -> ClientSession.current() == null, 20);
        step("weave_result_settle", () -> {}, 10);
        step("weave_result", () -> {
            shot(mc, "screen_loom_result");
            ItemStack out = serverSlot(mc, base.offset(6, 0, 0), Slots.LOOM_OUT_A);
            CHECKS.put("woven_20_wool", out.is(Items.WHITE_WOOL) && out.getCount() == 20);
            CHECKS.put("weave_next_batch", hasVisibleWidget(mc.screen,
                    Component.translatable("button.immersive_wool.next_batch").getString()));
        }, 10);
        step("close_loom", () -> mc.player.closeContainer(), 10);
        step("guide", () -> ClientHooks.openGuide("first_bed"), 20);
        step("guide_shot", () -> validateAndShot(mc, "guide", "guide_first_bed"), 10);
        step("guide_scroll", () -> exerciseGuideScroll(mc), 5);
        step("guide_first_bed_bottom", () -> {
            CHECKS.put("guide_end_key", mc.screen != null && mc.screen.keyPressed(GLFW.GLFW_KEY_END, 0, 0));
        }, 5);
        step("guide_first_bed_bottom_shot", () -> shot(mc, "guide_first_bed_scrolled_bottom"), 10);
        step("guide_first_bed_top", () -> {
            if (mc.screen != null) mc.screen.keyPressed(GLFW.GLFW_KEY_HOME, 0, 0);
        }, 5);
        step("guide_yield", () -> CHECKS.put("guide_button_navigation_yield",
                navigateWidget(mc.screen, Component.translatable("guide.immersive_wool.yield.title").getString(), -1)), 20);
        step("guide_yield_shot", () -> shot(mc, "guide_yield"), 10);
        step("guide_compat", () -> CHECKS.put("guide_button_navigation_compatibility",
                navigateWidget(mc.screen, Component.translatable("guide.immersive_wool.compatibility.title").getString(), -1)), 20);
        step("guide_compat_shot", () -> shot(mc, "guide_compatibility"), 10);
        accessibilitySteps(mc);
        step("practice", () -> ClientHooks.openPractice(Operation.WEAVING), 90);
        step("practice_work_key", () -> {
            int key = KeyBindings.WORK.getKey().getValue();
            CHECKS.put("practice_single_action_work_key", mc.screen != null && mc.screen.keyPressed(key, 0, 0));
        }, 3);
        step("practice_shot", () -> validateAndShot(mc, "practice", "practice_weaving_single_action_key"), 10);
        step("practice_work_key_release", () -> {
            if (mc.screen != null) mc.screen.keyReleased(KeyBindings.WORK.getKey().getValue(), 0, 0);
        }, 2);
        step("close_screens", () -> mc.setScreen(null), 10);
        step("contrast_on", () -> open(mc, base.offset(0, 0, 3)), 30);
        step("contrast_shot", () -> shot(mc, "screen_tub_high_contrast"), 10);
        step("contrast_off", () -> mc.player.closeContainer(), 10);
        step("small_loom", () -> open(mc, base.offset(6, 0, 0)), 30);
        step("small_loom_shot", () -> validateAndShot(mc, "loom_small", "screen_loom_small_max_scale"), 10);
        step("close_small_loom", () -> mc.player.closeContainer(), 10);
        step("gui_scale_1", () -> {
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
            open(mc, base.offset(6, 0, 0));
        }, 30);
        step("gui_scale_1_shot", () -> {
            CHECKS.put("gui_scale_1_applied", mc.getWindow().getGuiScale() == 1.0);
            validateAndShot(mc, "loom_gui_scale_1", "screen_loom_gui_scale_1");
        }, 10);
        step("close_gui_scale_1", () -> mc.player.closeContainer(), 10);
        FocusTour.addSteps(mc, () -> base, CHECKS, ClientSmokeTest::stepUntil, ClientSmokeTest::shot);
        step("checks", () -> runChecks(mc), 5);
    }

    /** Short rerun for presentation/accessibility evidence without overwriting the archived full workflow result. */
    private static void focusedUxScript(Minecraft mc) {
        CHECKS.put("ux_only", true);
        step("ux_initial_contrast", () -> CHECKS.put("ux_initial_high_contrast_false", !ClientConfig.HIGH_CONTRAST.get()), 5);
        step("ux_open_tub_normal", () -> open(mc, base.offset(0, 0, 3)), 30);
        step("ux_tub_normal", () -> validateAndShot(mc, "ux_tub_normal", "screen_tub_normal"), 10);
        step("ux_close_tub", () -> mc.player.closeContainer(), 10);
        step("ux_guide", () -> ClientHooks.openGuide("first_bed"), 20);
        step("ux_guide_bounds", () -> validateAndShot(mc, "ux_guide", "guide_first_bed"), 10);
        step("ux_guide_end", () -> CHECKS.put("ux_guide_end_key",
                mc.screen != null && mc.screen.keyPressed(GLFW.GLFW_KEY_END, 0, 0)), 5);
        step("ux_guide_bottom", () -> shot(mc, "guide_first_bed_scrolled_bottom"), 10);
        accessibilitySteps(mc);
        step("ux_practice", () -> ClientHooks.openPractice(Operation.WEAVING), 40);
        step("ux_practice_work", () -> CHECKS.put("ux_practice_work_key", mc.screen != null
                && mc.screen.keyPressed(KeyBindings.WORK.getKey().getValue(), 0, 0)), 3);
        step("ux_practice_shot", () -> validateAndShot(mc, "ux_practice", "practice_weaving_single_action_key"), 10);
        step("ux_practice_release", () -> {
            if (mc.screen != null) mc.screen.keyReleased(KeyBindings.WORK.getKey().getValue(), 0, 0);
            mc.setScreen(null);
        }, 10);
        step("ux_open_contrast_tub", () -> open(mc, base.offset(0, 0, 3)), 30);
        step("ux_contrast_tub", () -> validateAndShot(mc, "ux_tub_contrast", "screen_tub_high_contrast"), 10);
        step("ux_close_contrast_tub", () -> mc.player.closeContainer(), 10);
        step("ux_open_max_loom", () -> open(mc, base.offset(6, 0, 0)), 30);
        step("ux_max_loom", () -> validateAndShot(mc, "ux_loom_max", "screen_loom_small_max_scale"), 10);
        step("ux_close_max_loom", () -> mc.player.closeContainer(), 10);
        step("ux_gui_scale_1", () -> {
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
            open(mc, base.offset(6, 0, 0));
        }, 30);
        step("ux_gui_scale_1_shot", () -> {
            CHECKS.put("ux_gui_scale_1_applied", mc.getWindow().getGuiScale() == 1.0);
            validateAndShot(mc, "ux_loom_gui_scale_1", "screen_loom_gui_scale_1");
        }, 10);
        step("ux_close_gui_scale_1", () -> mc.player.closeContainer(), 10);
        step("ux_checks", () -> runChecks(mc), 5);
    }

    private static void accessibilitySteps(Minecraft mc) {
        step("accessibility", () -> mc.setScreen(new AccessibilityScreen(null)), 20);
        step("accessibility_single_action", () -> toggleAccessibility(mc.screen, "single_action",
                "accessibility.immersive_wool.single_action", ClientConfig.SINGLE_ACTION_WEAVING.get()), 6);
        step("accessibility_high_contrast", () -> toggleAccessibility(mc.screen, "high_contrast",
                "accessibility.immersive_wool.high_contrast", ClientConfig.HIGH_CONTRAST.get()), 6);
        step("accessibility_reduced_motion", () -> toggleAccessibility(mc.screen, "reduced_motion",
                "accessibility.immersive_wool.reduced_motion", ClientConfig.REDUCED_MOTION.get()), 6);
        step("accessibility_station_mute", () -> muteAccessibilitySlider(mc.screen, "station_volume",
                "accessibility.immersive_wool.station_volume", ClientConfig.STATION_VOLUME.get()), 6);
        step("accessibility_session_mute", () -> muteAccessibilitySlider(mc.screen, "session_volume",
                "accessibility.immersive_wool.session_volume", ClientConfig.SESSION_VOLUME.get()), 10);
        step("accessibility_final", ClientSmokeTest::checkAccessibilityFinal, 10);
        step("accessibility_shot", () -> validateAndShot(mc, "accessibility", "screen_accessibility_small_max_scale"), 10);
    }

    private static void stationCloseup(Minecraft mc, String name, int xOffset) {
        step("closeup_" + name, () -> beginWorldCapture(mc, base.offset(xOffset, 0, 0)), 20);
        step("closeup_" + name + "_shot", () -> {
            if (name.equals("rack")) {
                var rack = (DryingRackBlockEntity) mc.level.getBlockEntity(base.offset(2, 0, 0));
                CHECKS.put("client_rack_lane_view", rack != null && rack.view(0) != null && rack.view(0).color() != null);
            }
            CHECKS.put("world_close_" + name + "_framed", captureIsFramed(mc));
            shot(mc, "world_close_" + name);
            endWorldCapture(mc);
        }, 10);
    }

    private static void checkSmallWindow(Minecraft mc) {
        var window = mc.getWindow();
        int maximum = window.calculateScale(0, mc.isEnforceUnicode());
        CHECKS.put("small_window_854x480", window.getWidth() <= 854 && window.getHeight() <= 480);
        CHECKS.put("max_allowed_gui_scale", window.getGuiScale() == maximum);
        CHECKS.put("maximum_gui_scale", maximum);
        CHECKS.put("usable_scaled_canvas", window.getGuiScaledWidth() >= 320 && window.getGuiScaledHeight() >= 240);
    }

    /** Assertions use the actual widgets produced by the current screen, never station layout constants. */
    private static void validateAndShot(Minecraft mc, String key, String screenshot) {
        Screen screen = mc.screen;
        boolean found = false;
        boolean bounds = screen != null;
        boolean buttonFound = false;
        boolean buttonBounds = screen != null;
        if (screen != null) {
            for (var child : screen.children()) {
                if (!(child instanceof AbstractWidget widget) || !widget.visible) continue;
                found = true;
                boolean inBounds = widget.getX() >= 0 && widget.getY() >= 0
                        && widget.getX() + widget.getWidth() <= screen.width
                        && widget.getY() + widget.getHeight() <= screen.height;
                bounds &= inBounds;
                if (widget instanceof AbstractButton) {
                    buttonFound = true;
                    buttonBounds &= inBounds;
                }
            }
        }
        CHECKS.put(key + "_visible_widgets", found);
        CHECKS.put(key + "_widget_bounds", bounds);
        CHECKS.put(key + "_button_bounds", buttonFound && buttonBounds);
        CHECKS.put(key + "_tab_focus", focusRealWidget(screen));
        shot(mc, screenshot);
    }

    private static boolean focusRealWidget(Screen screen) {
        if (screen == null) return false;
        int attempts = Math.max(1, screen.children().size() + 1);
        for (int i = 0; i < attempts; i++) {
            screen.keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
            if (screen.getFocused() instanceof AbstractWidget widget && widget.visible && widget.active) return true;
        }
        return false;
    }

    private static boolean hasVisibleWidget(Screen screen, String label) {
        if (screen == null) return false;
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible && widget.getMessage().getString().contains(label)) return true;
        }
        return false;
    }

    private static boolean pressWidget(Screen screen, String label) {
        if (screen == null) return false;
        for (var child : screen.children()) {
            if (child instanceof AbstractButton button && button.visible && button.active && button.getMessage().getString().contains(label)) {
                button.onPress();
                return true;
            }
        }
        return false;
    }

    private static boolean navigateWidget(Screen screen, String label, double scroll) {
        if (pressWidget(screen, label)) return true;
        if (screen == null) return false;
        for (int i = 0; i < 12; i++) {
            screen.mouseScrolled(screen.width / 2.0, screen.height / 2.0, scroll);
            if (pressWidget(screen, label)) return true;
        }
        return false;
    }

    private static void exerciseGuideScroll(Minecraft mc) {
        Screen screen = mc.screen;
        boolean wheel = screen != null && screen.mouseScrolled(screen.width / 2.0, screen.height / 2.0, -1);
        boolean page = screen != null && screen.keyPressed(GLFW.GLFW_KEY_PAGE_DOWN, 0, 0);
        boolean home = screen != null && screen.keyPressed(GLFW.GLFW_KEY_HOME, 0, 0);
        CHECKS.put("guide_scroll_controls", wheel && page && home && mc.screen == screen);
    }

    private static void toggleAccessibility(Screen screen, String id, String translationKey, boolean beforeValue) {
        String label = Component.translatable(translationKey).getString();
        String beforeLabel = widgetLabel(screen, label);
        String on = Component.translatable("options.on").getString();
        boolean visuallyOn = !beforeLabel.isEmpty() && beforeLabel.contains(on);
        boolean interacted = !beforeLabel.isEmpty() && (visuallyOn || pressWidget(screen, label));
        boolean afterValue = accessibilityToggleValue(id);
        String afterLabel = widgetLabel(screen, label);
        CHECKS.put("accessibility_" + id + "_interaction", interacted);
        CHECKS.put("accessibility_" + id + "_trace", "before=" + beforeValue + " label='" + beforeLabel
                + "' after=" + afterValue + " label='" + afterLabel + "'");
    }

    private static boolean accessibilityToggleValue(String id) {
        return switch (id) {
            case "single_action" -> ClientConfig.SINGLE_ACTION_WEAVING.get();
            case "high_contrast" -> ClientConfig.HIGH_CONTRAST.get();
            case "reduced_motion" -> ClientConfig.REDUCED_MOTION.get();
            default -> false;
        };
    }

    private static void muteAccessibilitySlider(Screen screen, String id, String translationKey, double beforeValue) {
        String label = Component.translatable(translationKey).getString();
        String beforeLabel = widgetLabel(screen, label);
        boolean interacted = setSliderToMinimum(screen, label);
        double afterValue = id.equals("station_volume") ? ClientConfig.STATION_VOLUME.get() : ClientConfig.SESSION_VOLUME.get();
        CHECKS.put("accessibility_" + id + "_interaction", interacted);
        CHECKS.put("accessibility_" + id + "_trace", "before=" + beforeValue + " label='" + beforeLabel
                + "' after=" + afterValue + " label='" + widgetLabel(screen, label) + "'");
    }

    private static void checkAccessibilityFinal() {
        CHECKS.put("accessibility_real_controls", passed("accessibility_single_action_interaction")
                && passed("accessibility_high_contrast_interaction") && passed("accessibility_reduced_motion_interaction")
                && passed("accessibility_station_volume_interaction") && passed("accessibility_session_volume_interaction"));
        CHECKS.put("single_action_weaving_toggle", ClientConfig.SINGLE_ACTION_WEAVING.get());
        CHECKS.put("high_contrast_toggle", ClientConfig.HIGH_CONTRAST.get());
        CHECKS.put("reduced_motion_toggle", ClientConfig.REDUCED_MOTION.get());
        CHECKS.put("muted_audio_sliders", ClientConfig.STATION_VOLUME.get() <= 0.01 && ClientConfig.SESSION_VOLUME.get() <= 0.01);
        CHECKS.put("accessibility_final_values", "single=" + ClientConfig.SINGLE_ACTION_WEAVING.get()
                + " contrast=" + ClientConfig.HIGH_CONTRAST.get() + " reduced=" + ClientConfig.REDUCED_MOTION.get()
                + " station_volume=" + ClientConfig.STATION_VOLUME.get() + " session_volume=" + ClientConfig.SESSION_VOLUME.get());
    }

    private static String widgetLabel(Screen screen, String label) {
        if (screen == null) return "";
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible && widget.getMessage().getString().contains(label)) {
                return widget.getMessage().getString();
            }
        }
        return "";
    }

    private static boolean setSliderToMinimum(Screen screen, String label) {
        if (screen == null) return false;
        for (var child : screen.children()) {
            if (child instanceof AbstractSliderButton slider && slider.visible && slider.active
                    && slider.getMessage().getString().contains(label)) {
                double x = slider.getX() + 1;
                double y = slider.getY() + slider.getHeight() / 2.0;
                slider.mouseClicked(x, y, 0);
                slider.mouseReleased(x, y, 0);
                return true;
            }
        }
        return false;
    }

    private static void stage(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        BlockPos at = mc.player.blockPosition().offset(-3, 0, -6);
        base = at;
        chainBase = at.offset(0, 0, -4);
        server.execute(() -> {
            var level = server.overworld();
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            Block[] row = {ModBlocks.WASH_TUB.get(), ModBlocks.DRYING_RACK.get(), ModBlocks.SPINNING_WHEEL.get(), ModBlocks.WEAVERS_LOOM.get()};
            for (int i = 0; i < row.length; i++) level.setBlockAndUpdate(at.offset(i * 2, 0, 0), row[i].defaultBlockState());
            for (int i = 0; i < row.length; i++) level.setBlockAndUpdate(chainBase.offset(i * 2, 0, 0), row[i].defaultBlockState());
            level.setBlockAndUpdate(at.offset(0, 0, 3), ModBlocks.WASH_TUB.get().defaultBlockState());
            WashTubBlockEntity tub = (WashTubBlockEntity) level.getBlockEntity(at);
            tub.tank().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
            tub.items().setStackInSlot(Slots.TUB_INPUT, new ItemStack(ModItems.material(Stage.RAW, DyeColor.WHITE), 12));
            tub.start(player, false);
            DryingRackBlockEntity rack = (DryingRackBlockEntity) level.getBlockEntity(at.offset(2, 0, 0));
            rack.items().insertItem(0, new ItemStack(ModItems.material(Stage.WET, DyeColor.WHITE), 16), false);
            rack.items().insertItem(1, new ItemStack(ModItems.material(Stage.WET, DyeColor.RED), 9), false);
            rack.items().setStackInSlot(3, new ItemStack(ModItems.material(Stage.CLEAN, DyeColor.LIGHT_BLUE), 5));
            SpinningWheelBlockEntity wheel = (SpinningWheelBlockEntity) level.getBlockEntity(at.offset(4, 0, 0));
            wheel.items().setStackInSlot(Slots.WHEEL_INPUT, new ItemStack(ModItems.material(Stage.CLEAN, DyeColor.WHITE), 3));
            wheel.items().setStackInSlot(Slots.WHEEL_TOOL, new ItemStack(ModItems.HAND_CARDERS.get()));
            WeaversLoomBlockEntity loom = (WeaversLoomBlockEntity) level.getBlockEntity(at.offset(6, 0, 0));
            loom.items().setStackInSlot(0, YarnData.withGrade(new ItemStack(ModItems.material(Stage.YARN, DyeColor.WHITE), 64), YarnGrade.MASTERWORK));
            loom.items().setStackInSlot(Slots.LOOM_TOOL, new ItemStack(ModItems.WEAVERS_SHUTTLE.get()));
            // Separate first-bed chain: only the raw starting material and reusable tools are staged. Every intermediate
            // stack is moved from the preceding station's actual output after its real clock/session completes.
            WashTubBlockEntity chainTub = (WashTubBlockEntity) level.getBlockEntity(chainBase);
            chainTub.tank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            chainTub.items().setStackInSlot(Slots.TUB_INPUT, new ItemStack(ModItems.material(Stage.RAW, DyeColor.WHITE), 3));
            chainTub.start(player, false);
            SpinningWheelBlockEntity chainWheel = (SpinningWheelBlockEntity) level.getBlockEntity(chainBase.offset(4, 0, 0));
            chainWheel.items().setStackInSlot(Slots.WHEEL_TOOL, new ItemStack(ModItems.HAND_CARDERS.get()));
            WeaversLoomBlockEntity chainLoom = (WeaversLoomBlockEntity) level.getBlockEntity(chainBase.offset(6, 0, 0));
            chainLoom.items().setStackInSlot(Slots.LOOM_TOOL, new ItemStack(ModItems.WEAVERS_SHUTTLE.get()));
            WashTubBlockEntity dye = (WashTubBlockEntity) level.getBlockEntity(at.offset(0, 0, 3));
            dye.tank().fill(new FluidStack(Fluids.WATER, 2500), IFluidHandler.FluidAction.EXECUTE);
            dye.handleAction(player, StationAction.TOGGLE_MODE);
            dye.items().setStackInSlot(Slots.TUB_INPUT, YarnData.withGrade(new ItemStack(ModItems.material(Stage.YARN, DyeColor.WHITE), 32), YarnGrade.FINE));
            dye.items().setStackInSlot(Slots.TUB_DYE, new ItemStack(Items.BLUE_DYE, 2));
            player.teleportTo(level, at.getX() + 3.5, at.getY() + 0.2, at.getZ() + 5.5, 180F, 25F);
        });
    }

    /** A copy of a server-side station slot, read on the server thread (off-thread block entity reads return null). */
    private static ItemStack serverSlot(Minecraft mc, BlockPos pos, int slot) {
        IntegratedServer server = mc.getSingleplayerServer();
        return server.submit(() -> ((StationBlockEntity) server.overworld().getBlockEntity(pos)).items().getStackInSlot(slot).copy()).join();
    }

    private static boolean serverSlotIs(Minecraft mc, BlockPos pos, int slot, Item item, int count) {
        ItemStack stack = serverSlot(mc, pos, slot);
        return stack.is(item) && stack.getCount() == count;
    }

    /** Moves, unchanged, the exact output made by one real station into the next station's public input. */
    private static boolean moveActualOutput(Minecraft mc, BlockPos from, int fromSlot, BlockPos to, int toSlot,
                                            Item expected, int count) {
        IntegratedServer server = mc.getSingleplayerServer();
        return server.submit(() -> {
            StationBlockEntity source = (StationBlockEntity) server.overworld().getBlockEntity(from);
            StationBlockEntity destination = (StationBlockEntity) server.overworld().getBlockEntity(to);
            ItemStack actual = source.items().getStackInSlot(fromSlot);
            if (!actual.is(expected) || actual.getCount() != count
                    || !destination.items().insertItem(toSlot, actual.copy(), true).isEmpty()) return false;
            ItemStack moved = source.items().extractItem(fromSlot, count, false);
            return moved.is(expected) && moved.getCount() == count && destination.items().insertItem(toSlot, moved, false).isEmpty();
        }).join();
    }

    private static boolean vanillaBedAccepts(Minecraft mc, ItemStack actualWool) {
        if (!actualWool.is(Items.WHITE_WOOL) || actualWool.getCount() < 3) return false;
        IntegratedServer server = mc.getSingleplayerServer();
        return server.submit(() -> {
            BedCraftingGrid grid = new BedCraftingGrid();
            for (int i = 0; i < 3; i++) grid.setItem(i, actualWool.copyWithCount(1));
            for (int i = 3; i < 6; i++) grid.setItem(i, new ItemStack(Items.OAK_PLANKS));
            return server.overworld().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .anyMatch(recipe -> recipe.getResultItem(server.overworld().registryAccess()).is(Items.WHITE_BED)
                            && recipe.matches(grid, server.overworld()));
        }).join();
    }

    private static final class BedCraftingGrid extends SimpleContainer implements CraftingContainer {
        BedCraftingGrid() {
            super(9);
        }

        @Override
        public int getWidth() {
            return 3;
        }

        @Override
        public int getHeight() {
            return 3;
        }

        @Override
        public List<ItemStack> getItems() {
            List<ItemStack> stacks = new ArrayList<>(9);
            for (int i = 0; i < 9; i++) stacks.add(getItem(i));
            return stacks;
        }

        @Override
        public void fillStackedContents(StackedContents contents) {
            for (int i = 0; i < 9; i++) contents.accountSimpleStack(getItem(i));
        }
    }

    private static void open(Minecraft mc, BlockPos pos) {
        IntegratedServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            var level = server.overworld();
            player.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 2.5, 180F, 20F);
            StationBlockEntity station = (StationBlockEntity) level.getBlockEntity(pos);
            NetworkHooks.openScreen(player, station, pos);
        });
    }

    private static void click(Minecraft mc, StationAction action) {
        if (mc.screen instanceof StationScreen<?> screen && mc.gameMode != null) {
            mc.gameMode.handleInventoryButtonClick(screen.getMenu().containerId, action.id());
        } else {
            CHECKS.put("click_without_screen_" + action.name().toLowerCase(), false);
        }
    }

    private static void runChecks(Minecraft mc) {
        if (!UX_ONLY) {
            CHECKS.put("scripted_chain", passed("scripted_chain_wash_to_dry") && passed("scripted_chain_dry_to_spin")
                    && passed("scripted_chain_spun_12_actual_yarn") && passed("scripted_chain_spin_to_weave")
                    && passed("scripted_chain_woven_bed_wool") && passed("scripted_chain_vanilla_bed_recipe"));
        }
        CHECKS.put("client_recipes_washing", !mc.level.getRecipeManager().getAllRecipesFor(com.otectus.immersivewool.registry.ModRecipeTypes.WASHING.get()).isEmpty());
        CHECKS.put("client_index_complete", com.otectus.immersivewool.recipe.RecipeIndex.get(mc.level).coverageGaps().isEmpty());
        CHECKS.put("missing_textures", missingSprites(mc));
        CHECKS.put("yarn_tooltip", new ItemStack(ModItems.material(Stage.YARN, DyeColor.RED)).getTooltipLines(mc.player,
                net.minecraft.world.item.TooltipFlag.NORMAL).size() >= 3);
    }

    private static boolean passed(String check) {
        return Boolean.TRUE.equals(CHECKS.get(check));
    }

    /** Material and tool item models must not resolve to the missing model. */
    private static boolean missingSprites(Minecraft mc) {
        var models = mc.getItemRenderer().getItemModelShaper();
        var missing = mc.getModelManager().getMissingModel();
        for (var item : ModItems.ITEMS.getEntries()) {
            if (models.getItemModel(item.get()) == missing) {
                log("missing model for " + item.getId());
                return false;
            }
        }
        return true;
    }

    private static void createWorld(Minecraft mc) {
        String name = "WoolSmoke" + System.currentTimeMillis();
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(20261101L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    private static void shot(Minecraft mc, String name) {
        mc.getToasts().clear();
        Screenshot.grab(mc.gameDirectory, (UX_ONLY ? "smoketest_ux_" : "smoketest_") + name + ".png",
                mc.getMainRenderTarget(), msg -> log("screenshot " + name));
    }

    private static boolean allPassed() {
        for (Object value : CHECKS.values()) {
            if (value instanceof Boolean b && !b) return false;
        }
        return !CHECKS.containsKey("agent_exception");
    }

    private static void finish(Minecraft mc, boolean pass, String reason) {
        finished = true;
        if (captureFraming != null) {
            endWorldCapture(mc);
            liveSessionScreen = null;
        }
        boolean restored = restoreSettings(mc);
        CHECKS.put("settings_restored", restored);
        pass &= restored;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pass", pass);
        result.put("reason", reason);
        result.put("checks", CHECKS);
        try {
            Files.createDirectories(Path.of(OUTPUT));
            Files.writeString(Path.of(OUTPUT, UX_ONLY ? "smoketest-result-ux.json" : "smoketest-result.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(result), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ImmersiveWool.LOGGER.error("SMOKETEST could not write result", e);
        }
        log("finished: pass=" + pass + " (" + reason + ")");
        mc.stop();
    }

    private static void sizeWindow(Minecraft mc) {
        mc.getWindow().setWindowed(854, 480);
        if (System.getenv("HYPRLAND_INSTANCE_SIGNATURE") == null) return;
        String target = "window = \"pid:" + ProcessHandle.current().pid() + "\"";
        Thread thread = new Thread(() -> {
            for (String dispatch : new String[]{"hl.dsp.window.float({ action = \"enable\", " + target + " })",
                    "hl.dsp.window.resize({ x = 854, y = 480, relative = false, " + target + " })"}) {
                try {
                    new ProcessBuilder("hyprctl", "dispatch", dispatch).redirectErrorStream(true)
                            .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
                } catch (IOException e) {
                    log("hyprctl unavailable: " + e.getMessage());
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }, "smoketest-window");
        thread.setDaemon(true);
        thread.start();
    }

    private static void captureSettings(Minecraft mc) {
        originalSettings = new SettingsSnapshot(mc.options.enableVsync().get(), mc.options.pauseOnLostFocus,
                mc.options.guiScale().get(), mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.tutorialStep,
                ClientConfig.HOLD_MODE.get(), ClientConfig.SINGLE_ACTION_WEAVING.get(), ClientConfig.MOUSE_CONTROLS.get(),
                ClientConfig.REQUESTED_ASSIST.get(), ClientConfig.RELAXED_MODE.get(), ClientConfig.HIGH_CONTRAST.get(),
                ClientConfig.MARKER_SCALE.get(), ClientConfig.REDUCED_MOTION.get(), ClientConfig.STATION_VOLUME.get(),
                ClientConfig.SESSION_VOLUME.get(), ClientConfig.SHOW_HINTS.get());
    }

    private static boolean restoreSettings(Minecraft mc) {
        if (originalSettings == null) return false;
        try {
            mc.setScreen(null);
            // The process is exiting: stop only our client config's watch before this batch restore.
            // Auto-save otherwise queues reloads of intermediate files which can overwrite later restored values.
            // Watching remains enabled throughout the actual UI interactions above.
            for (var config : net.minecraftforge.fml.config.ConfigTracker.INSTANCE.configSets()
                    .get(net.minecraftforge.fml.config.ModConfig.Type.CLIENT)) {
                if (config.getSpec() == ClientConfig.SPEC)
                    com.electronwill.nightconfig.core.file.FileWatcher.defaultInstance().removeWatch(config.getFullPath());
            }
            mc.options.enableVsync().set(originalSettings.vsync());
            mc.options.pauseOnLostFocus = originalSettings.pauseOnLostFocus();
            mc.options.guiScale().set(originalSettings.guiScale());
            mc.getTutorial().setStep(originalSettings.tutorialStep());
            mc.getWindow().setWindowed(originalSettings.windowWidth(), originalSettings.windowHeight());
            mc.resizeDisplay();
            ClientConfig.HOLD_MODE.set(originalSettings.holdMode());
            ClientConfig.SINGLE_ACTION_WEAVING.set(originalSettings.singleAction());
            ClientConfig.MOUSE_CONTROLS.set(originalSettings.mouseControls());
            ClientConfig.REQUESTED_ASSIST.set(originalSettings.requestedAssist());
            ClientConfig.RELAXED_MODE.set(originalSettings.relaxed());
            ClientConfig.HIGH_CONTRAST.set(originalSettings.highContrast());
            ClientConfig.MARKER_SCALE.set(originalSettings.markerScale());
            ClientConfig.REDUCED_MOTION.set(originalSettings.reducedMotion());
            ClientConfig.STATION_VOLUME.set(originalSettings.stationVolume());
            ClientConfig.SESSION_VOLUME.set(originalSettings.sessionVolume());
            ClientConfig.SHOW_HINTS.set(originalSettings.showHints());
            ClientConfig.SPEC.save();
            // Tutorial#setStep saves Options before the remaining restoration is complete; persist the final state too.
            mc.options.save();
            com.otectus.immersivewool.client.session.SessionInput.automationDriven = false;
            List<String> mismatches = new ArrayList<>();
            restored(mismatches, "vsync", mc.options.enableVsync().get() == originalSettings.vsync());
            restored(mismatches, "pause_on_lost_focus", mc.options.pauseOnLostFocus == originalSettings.pauseOnLostFocus());
            restored(mismatches, "gui_scale", mc.options.guiScale().get() == originalSettings.guiScale());
            restored(mismatches, "tutorial", mc.options.tutorialStep == originalSettings.tutorialStep());
            restored(mismatches, "hold_mode", ClientConfig.HOLD_MODE.get() == originalSettings.holdMode());
            restored(mismatches, "single_action", ClientConfig.SINGLE_ACTION_WEAVING.get() == originalSettings.singleAction());
            restored(mismatches, "mouse_controls", ClientConfig.MOUSE_CONTROLS.get() == originalSettings.mouseControls());
            restored(mismatches, "requested_assist", Double.compare(ClientConfig.REQUESTED_ASSIST.get(), originalSettings.requestedAssist()) == 0);
            restored(mismatches, "relaxed", ClientConfig.RELAXED_MODE.get() == originalSettings.relaxed());
            restored(mismatches, "high_contrast", ClientConfig.HIGH_CONTRAST.get() == originalSettings.highContrast());
            restored(mismatches, "marker_scale", Double.compare(ClientConfig.MARKER_SCALE.get(), originalSettings.markerScale()) == 0);
            restored(mismatches, "reduced_motion", ClientConfig.REDUCED_MOTION.get() == originalSettings.reducedMotion());
            restored(mismatches, "station_volume", Double.compare(ClientConfig.STATION_VOLUME.get(), originalSettings.stationVolume()) == 0);
            restored(mismatches, "session_volume", Double.compare(ClientConfig.SESSION_VOLUME.get(), originalSettings.sessionVolume()) == 0);
            restored(mismatches, "show_hints", ClientConfig.SHOW_HINTS.get() == originalSettings.showHints());
            if (!mismatches.isEmpty()) {
                String detail = String.join(",", mismatches);
                CHECKS.put("settings_restore_mismatches", detail);
                log("settings restore mismatches: " + detail);
            }
            return mismatches.isEmpty();
        } catch (RuntimeException e) {
            ImmersiveWool.LOGGER.error("SMOKETEST could not restore settings", e);
            return false;
        }
    }

    private static void restored(List<String> mismatches, String name, boolean matches) {
        if (!matches) mismatches.add(name);
    }

    private static void log(String message) {
        ImmersiveWool.LOGGER.info("SMOKETEST {}", message);
    }

    private ClientSmokeTest() {}
}
