package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.SessionControlPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Accessibility and presentation settings (client config): hold or toggle, reduced-input weaving, mouse equivalents,
 * requested assistance, relaxed mode, high contrast, marker size, reduced motion, hints and sound sliders, plus a link
 * to the key bindings. Opening it from a session pauses the session; leaving resumes it with a fresh count-in.
 */
public class AccessibilityScreen extends Screen {
    @Nullable private final Screen previous;

    public AccessibilityScreen(@Nullable Screen previous) {
        super(Component.translatable("accessibility.immersive_wool.title"));
        this.previous = previous;
    }

    /** Tells the server what assistance this player asks for; the server caps and approves it at Start. */
    public static void sendAssistRequest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        int permille = (int) Math.round(ClientConfig.REQUESTED_ASSIST.get() * 1000);
        int value = (permille & 0xFFFF) | (ClientConfig.RELAXED_MODE.get() ? 1 << 16 : 0);
        ModNetwork.CHANNEL.sendToServer(new SessionControlPacket(0, SessionControlPacket.ASSIST, value));
    }

    @Override
    protected void init() {
        int panelH = 232;
        int top = Math.max(4, (height - panelH) / 2);
        int x = width / 2 - 155;
        int y = top + 36;
        int w = 150;
        addRenderableWidget(CycleButton.<ClientConfig.FocusCameraMode>builder(m -> Component.translatable("accessibility.immersive_wool.camera." + m.name().toLowerCase()))
                .withValues(ClientConfig.FocusCameraMode.values())
                .withInitialValue(ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC))
                .create(x, y, w, 18, Component.translatable("accessibility.immersive_wool.camera"), (b, v) -> ClientConfig.FOCUS_CAMERA_MODE.set(v)));
        addRenderableWidget(CycleButton.<ClientConfig.HandVisibility>builder(m -> Component.translatable("accessibility.immersive_wool.hands." + m.name().toLowerCase()))
                .withValues(ClientConfig.HandVisibility.values())
                .withInitialValue(ClientConfig.get(ClientConfig.HAND_VISIBILITY, ClientConfig.HandVisibility.HANDS_AND_TOOLS))
                .create(x + 160, y, w, 18, Component.translatable("accessibility.immersive_wool.hands"), (b, v) -> ClientConfig.HAND_VISIBILITY.set(v)));

        toggle(x, y + 20, w, "focus_hints", ClientConfig.SHOW_FOCUS_HINTS);
        toggle(x + 160, y + 20, w, "hold_repeat", ClientConfig.HOLD_TO_REPEAT_WEAVING);

        addRenderableWidget(new Slider(x, y + 40, w, "drag_sensitivity", ClientConfig.getDouble(ClientConfig.DRAG_SENSITIVITY, 1.0), 0.25, 3.0,
                v -> ClientConfig.DRAG_SENSITIVITY.set(v), v -> String.format("x%.2f", v)));
        addRenderableWidget(new Slider(x + 160, y + 40, w, "target_assist", ClientConfig.getDouble(ClientConfig.TARGET_ASSIST_MARGIN, 1.0), 1.0, 1.75,
                v -> ClientConfig.TARGET_ASSIST_MARGIN.set(v), v -> String.format("x%.2f", v)));

        addRenderableWidget(CycleButton.<ClientConfig.HoldMode>builder(m -> Component.translatable("accessibility.immersive_wool.hold." + m.name().toLowerCase()))
                .withValues(ClientConfig.HoldMode.values()).withInitialValue(ClientConfig.HOLD_MODE.get())
                .create(x, y + 60, w, 18, Component.translatable("accessibility.immersive_wool.hold"), (b, v) -> ClientConfig.HOLD_MODE.set(v)));
        toggle(x + 160, y + 60, w, "single_action", ClientConfig.SINGLE_ACTION_WEAVING);
        toggle(x, y + 80, w, "mouse", ClientConfig.MOUSE_CONTROLS);
        toggle(x + 160, y + 80, w, "relaxed", ClientConfig.RELAXED_MODE);
        addRenderableWidget(new Slider(x, y + 100, w, "assist", ClientConfig.REQUESTED_ASSIST.get(), 1.0, 1.5,
                v -> ClientConfig.REQUESTED_ASSIST.set(v), v -> String.format("x%.2f", v)));
        addRenderableWidget(new Slider(x + 160, y + 100, w, "marker", ClientConfig.MARKER_SCALE.get(), 1.0, 2.0,
                v -> ClientConfig.MARKER_SCALE.set(v), v -> String.format("x%.1f", v)));
        toggle(x, y + 120, w, "high_contrast", ClientConfig.HIGH_CONTRAST);
        toggle(x + 160, y + 120, w, "reduced_motion", ClientConfig.REDUCED_MOTION);
        toggle(x, y + 140, w, "hints", ClientConfig.SHOW_HINTS);
        addRenderableWidget(Button.builder(Component.translatable("controls.keybinds"),
                b -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options))).bounds(x + 160, y + 140, w, 18).build(ArtButton::new));
        addRenderableWidget(new Slider(x, y + 160, w, "station_volume", ClientConfig.STATION_VOLUME.get(), 0.0, 1.0,
                v -> ClientConfig.STATION_VOLUME.set(v), v -> Math.round(v * 100) + "%"));
        addRenderableWidget(new Slider(x + 160, y + 160, w, "session_volume", ClientConfig.SESSION_VOLUME.get(), 0.0, 1.0,
                v -> ClientConfig.SESSION_VOLUME.set(v), v -> Math.round(v * 100) + "%"));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 100, y + 181, 200, 18).build(ArtButton::new));
    }

    private void toggle(int x, int y, int w, String key, ForgeConfigSpec.BooleanValue value) {
        addRenderableWidget(CycleButton.onOffBuilder(ClientConfig.getBoolean(value, false)).create(x, y, w, 18,
                Component.translatable("accessibility.immersive_wool." + key), (b, v) -> value.set(v)))
                .setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("accessibility.immersive_wool." + key + ".help")));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int top = Math.max(4, (height - 232) / 2);
        Panels.panel(g, width / 2 - 158, top, 316, 232);
        Panels.header(g, width / 2 - 158, top, 316);
        g.drawCenteredString(font, title, width / 2, top + 7, 0xFFF1D8);
        int cap = EffectiveSettings.client().maxAssistPermille();
        g.drawCenteredString(font, Component.translatable("accessibility.immersive_wool.server_cap", String.format("x%.2f", cap / 1000.0),
                Component.translatable(EffectiveSettings.client().allowRelaxedMode() ? "options.on" : "options.off")), width / 2, top + 24, Panels.dim());
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        ClientConfig.SPEC.save();
        sendAssistRequest();
        if (minecraft != null) minecraft.setScreen(previous);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class Slider extends AbstractSliderButton {
        private final String key;
        private final double min;
        private final double max;
        private final Consumer<Double> apply;
        private final java.util.function.Function<Double, String> format;

        Slider(int x, int y, int w, String key, double current, double min, double max, Consumer<Double> apply,
               java.util.function.Function<Double, String> format) {
            super(x, y, w, 20, Component.empty(), (current - min) / (max - min));
            this.key = key;
            this.min = min;
            this.max = max;
            this.apply = apply;
            this.format = format;
            updateMessage();
        }

        private double actual() {
            return min + (max - min) * value;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GuiArt.frame(g, "track", getX(), getY(), width, height);
            GuiArt.fill(g, getX() + 3, getY() + 3, (int) ((width - 6) * value), height - 6, 0x8C9C73);
            int knob = getX() + (int) (value * (width - 8));
            GuiArt.frame(g, isHoveredOrFocused() ? "button_hover" : "button", knob, getY(), 8, height);
            if (isFocused()) g.renderOutline(getX(), getY(), width, height, 0xFFFFEBC0);
            renderScrollingString(g, Minecraft.getInstance().font, 3, 0xFFF6E3);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("accessibility.immersive_wool." + key).append(": " + format.apply(actual())));
        }

        @Override
        protected void applyValue() {
            apply.accept(Math.round(actual() * 100) / 100.0);
        }
    }
}
