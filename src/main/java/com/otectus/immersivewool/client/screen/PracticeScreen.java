package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * No-cost practice of either skill: the real simulation and controls with the effective default profile, run entirely
 * on the client. It reserves nothing, sends nothing, produces nothing and fires no event or advancement.
 */
public class PracticeScreen extends Screen {
    private static final int W = 300;
    private static final int H = 164;

    @Nullable private final Screen previous;
    private final Operation operation;
    private ClientSession session;
    private final SpinningView spinningView = new SpinningView();
    private final WeavingView weavingView = new WeavingView();
    private int left;
    private int top;

    public PracticeScreen(@Nullable Screen previous, Operation operation) {
        super(Component.translatable(operation == Operation.SPINNING ? "practice.immersive_wool.spinning" : "practice.immersive_wool.weaving"));
        this.previous = previous;
        this.operation = operation;
        restart();
    }

    private void restart() {
        EffectiveSettings settings = EffectiveSettings.client();
        int requested = (int) Math.round(ClientConfig.REQUESTED_ASSIST.get() * 1000);
        int assist = settings.approveAssist(requested, ClientConfig.RELAXED_MODE.get());
        long seed = ThreadLocalRandom.current().nextLong();
        if (operation == Operation.SPINNING) {
            SpinningParams params = WoolData.client().spinningProfile(WoolData.DEFAULT_SPINNING);
            if (params == null) params = SpinningParams.DEFAULT;
            session = ClientSession.practice(operation, params.toArray(), seed, assist, params.countInTicks());
        } else {
            WeavingParams params = WoolData.client().weavingProfile(WoolData.DEFAULT_WEAVING);
            if (params == null) params = WeavingParams.DEFAULT;
            session = ClientSession.practice(operation, params.toArray(), seed, assist, params.countInTicks());
        }
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        addRenderableWidget(Button.builder(Component.translatable("button.immersive_wool.restart"), b -> restart())
                .bounds(left + 6, top + H - 22, 70, 16).build(ArtButton::new));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + W - 76, top + H - 22, 70, 16).build(ArtButton::new));
    }

    @Override
    public void tick() {
        session.tick();
        if (operation == Operation.SPINNING) spinningView.tick(session);
        else weavingView.tick(session);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        Panels.panel(g, left, top, W, H);
        Panels.header(g, left, top, W);
        g.drawString(font, title, left + 8, top + 9, 0xFFF1D8, false);
        if (operation == Operation.SPINNING) spinningView.render(g, font, session, left + 6, top + 28, 0xF0F0F0, partialTick);
        else weavingView.render(g, font, session, left + 6, top + 28, 0xF0F0F0, mouseX, mouseY, partialTick);
        if (session.ended()) {
            int score = session.sim().score();
            Component result = operation == Operation.SPINNING
                    ? Component.translatable("practice.immersive_wool.result_spin", score, Component.translatable(YarnGrade.fromScore(score).translationKey()))
                    : Component.translatable("practice.immersive_wool.result_weave", score);
            GuiArt.frame(g, "inset", left + 20, top + 50, W - 40, 36);
            g.drawCenteredString(font, result, left + W / 2, top + 58, 0xFFE0A0);
            g.drawCenteredString(font, Component.translatable("practice.immersive_wool.nothing_made"), left + W / 2, top + 72, 0xD0D0D0);
        }
        g.drawString(font, Component.translatable("practice.immersive_wool.note"), left + 82, top + H - 18, Panels.dim(), false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && session.input.keyPressed(keyCode, scanCode)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (session.input.keyReleased(keyCode, scanCode)) return true;
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (operation == Operation.SPINNING && ClientConfig.MOUSE_CONTROLS.get() && button == 0 && spinningView.contains(mx, my, left + 6, top + 28)) {
            session.input.togglePointerMain(true);
            return true;
        }
        if (operation == Operation.WEAVING && ClientConfig.MOUSE_CONTROLS.get() && button == 1
                && mx >= left + 6 && mx < left + W - 6 && my >= top + 28 && my < top + 28 + WeavingView.HEIGHT) {
            session.input.pointerPack = true;
            return true;
        }
        if (operation == Operation.WEAVING && button == 0 && weavingView.pointer(session, mx, my, left + 6, top + 28, true)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        session.input.togglePointerMain(false);
        weavingView.pointer(session, mx, my, left + 6, top + 28, false);
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(previous);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
