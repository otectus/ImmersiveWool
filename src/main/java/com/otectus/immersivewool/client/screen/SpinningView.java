package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.client.KeyBindings;
import com.otectus.immersivewool.client.animation.MechanicalAnimationState;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The carding-and-spinning session panel: a wheel that turns with the feed, carders whose fibres straighten with real
 * work, and a tension strip with a broad hatched target band, a shaped marker and words (Feed more, Ease off, Even
 * strand). Colour is never the only cue. The whole panel is also the large click target for Card/Feed.
 */
public final class SpinningView {
    public static final int WIDTH = 288;
    public static final int HEIGHT = 112;

    private MechanicalAnimationState.Rotor rotor = new MechanicalAnimationState.Rotor();
    private ClientSession lastSession;
    private int ticks;
    private int idleTicks;
    private int lastCardWork = -1;
    private float oldCard, card, oldSpin, spin, oldTension, tension;

    public void tick(ClientSession session) {
        SpinningSimulation sim = (SpinningSimulation) session.sim();
        if (lastSession != session) {
            lastSession = session;
            rotor = new MechanicalAnimationState.Rotor();
            card = sim.cardingProgress() / (float) SimMath.ONE;
            spin = sim.spinningProgress() / (float) SimMath.ONE;
            tension = sim.tension();
        }
        ticks++;
        oldCard = card; oldSpin = spin; oldTension = tension;
        card = sim.cardingProgress() / (float) SimMath.ONE;
        spin = sim.spinningProgress() / (float) SimMath.ONE;
        tension = sim.tension();
        if (sim.cardWork() == lastCardWork && sim.phase() == SpinningSimulation.PHASE_CARDING) idleTicks++;
        else idleTicks = 0;
        lastCardWork = sim.cardWork();
    }

    public void render(GuiGraphics g, Font font, ClientSession session, int x, int y, int fleeceRgb, float partialTick) {
        SpinningSimulation sim = (SpinningSimulation) session.sim();
        Panels.inset(g, x, y, WIDTH, HEIGHT);
        int textColor = 0xF4EBD9;
        boolean moving = !session.paused() && !session.ended() && session.countIn() == 0;
        float cardProgress = Mth.lerp(partialTick, oldCard, card);
        float spinProgress = Mth.lerp(partialTick, oldSpin, spin);
        float angle = (float) Math.toRadians(rotor.update(ticks + partialTick, sim.spinStep(),
                moving && sim.phase() == SpinningSimulation.PHASE_SPINNING, false,
                session.input.mainHeld() ? 22 : 16, ClientConfig.REDUCED_MOTION.get()));
        drawWheel(g, x + 3, y + 7, fleeceRgb, spinProgress, angle);
        int px = x + 84;
        int pw = WIDTH - 90;
        if (session.ended()) {
            return;
        }
        if (session.paused()) {
            g.drawCenteredString(font, Component.translatable("session.immersive_wool.paused"), px + pw / 2, y + 44, 0xFFFF80);
            return;
        }
        if (session.countIn() > 0) {
            int seconds = (session.countIn() + 19) / 20;
            g.drawCenteredString(font, Component.translatable("session.immersive_wool.count_in", seconds), px + pw / 2, y + 40, 0xFFFF80);
            g.drawCenteredString(font, Component.translatable(sim.phase() == SpinningSimulation.PHASE_CARDING
                    ? "session.immersive_wool.spin.ready_card" : "session.immersive_wool.spin.ready_feed"), px + pw / 2, y + 56, textColor);
            return;
        }
        if (sim.phase() == SpinningSimulation.PHASE_CARDING) {
            g.drawString(font, Component.translatable("session.immersive_wool.spin.carding"), px, y + 4, 0xFFE0A0, false);
            if (ClientConfig.SHOW_HINTS.get()) g.drawString(font, Component.translatable("session.immersive_wool.spin.carding_teach"), px, y + 14, 0xC8C8C8, false);
            drawCarders(g, px, y + 26, pw, 40, cardProgress, fleeceRgb);
            Panels.bar(g, px, y + 69, pw, 7, cardProgress, 0xE0C080);
            Component prompt = ClientConfig.HOLD_MODE.get() == ClientConfig.HoldMode.TOGGLE
                    ? Component.translatable("session.immersive_wool.spin.card_toggle", inputName())
                    : idleTicks > 20
                    ? Component.translatable("session.immersive_wool.spin.hold_card", inputName())
                    : Component.translatable("session.immersive_wool.spin.card_hint", inputName());
            Panels.wrapped(g, font, prompt, px, y + 80, pw, textColor);
            return;
        }
        // Spinning
        int step = Math.min(sim.spinStep(), sim.params().spinTicks() - 1);
        int center = sim.center(step);
        int half = sim.bandHalfWidth();
        int deviation = sim.deviation();
        boolean teaching = !sim.isScoredStep(sim.spinStep());
        g.drawString(font, Component.translatable("session.immersive_wool.spin.spinning"), px, y + 4, 0xFFE0A0, false);
        int stripY = y + 32;
        int stripW = pw;
        float scale = (float) ClientConfig.MARKER_SCALE.get().doubleValue();
        GuiArt.frame(g, "track", px, stripY, stripW, 12);
        int bandLeft = Mth.clamp(px + (center - half) * stripW / SimMath.ONE, px + 2, px + stripW - 2);
        int bandRight = Mth.clamp(px + (center + half) * stripW / SimMath.ONE, px + 2, px + stripW - 2);
        GuiArt.target(g, bandLeft, stripY + 2, bandRight - bandLeft, 8);
        int markerX = Mth.clamp(px + Math.round(Mth.lerp(partialTick, oldTension, tension) * stripW / SimMath.ONE), px + 6, px + stripW - 6);
        GuiArt.needle(g, markerX, stripY - 5, 22);
        g.drawString(font, Component.translatable("session.immersive_wool.spin.slack"), px, stripY + 15, 0xB0B0B0, false);
        Component taut = Component.translatable("session.immersive_wool.spin.taut");
        g.drawString(font, taut, px + stripW - font.width(taut), stripY + 15, 0xB0B0B0, false);
        Component status;
        int statusColor;
        if (deviation < 0) {
            status = Component.translatable("session.immersive_wool.spin.feed_more");
            statusColor = 0xFFC040;
        } else if (deviation > 0) {
            status = Component.translatable("session.immersive_wool.spin.ease_off");
            statusColor = 0xFF8060;
        } else {
            status = Component.translatable("session.immersive_wool.spin.even");
            statusColor = 0x80FF80;
        }
        g.drawString(font, status, px, y + 16, statusColor, false);
        if (teaching) {
            Component learn = Component.translatable("session.immersive_wool.spin.learning");
            g.drawString(font, learn, px + pw - font.width(learn), y + 4, 0xA0C0FF, false);
        }
        drawStrand(g, x + 64, y + 35, x + 74, y + 72, deviation, fleeceRgb);
        Panels.bar(g, px, y + 60, pw, 7, spinProgress, 0xC0A060);
        Panels.wrapped(g, font, Component.translatable(ClientConfig.HOLD_MODE.get() == ClientConfig.HoldMode.TOGGLE
                        ? "session.immersive_wool.spin.feed_toggle" : "session.immersive_wool.spin.feed_hint", inputName()),
                px, y + 72, pw, 0xD0D0D0);
        if (session.assist() > SimMath.ASSIST_NONE) {
            Component assist = Component.translatable("session.immersive_wool.assist", String.format("%.2f", session.assist() / 1000.0));
            g.drawString(font, assist, x + 4, y + HEIGHT - 10, 0xA0C0FF, false);
        }
    }

    private Component inputName() {
        Component key = KeyBindings.CARD_FEED.getTranslatedKeyMessage();
        return ClientConfig.MOUSE_CONTROLS.get() ? Component.translatable("session.immersive_wool.key_or_mouse", key) : key;
    }

    private void drawWheel(GuiGraphics g, int x, int y, int fleeceRgb, float progress, float angle) {
        GuiArt.sprite(g, "wheel_stand", x, y, 80, 90, 80, 90);
        // Both rim and spokes rotate, including a deliberately asymmetric twine repair.
        GuiArt.rotated(g, "wheel", x + 32, y + 46, 64, 64, 64, 64, angle);
        GuiArt.tint(g, fleeceRgb, 1);
        int remaining = Math.max(9, Math.round(22 - progress * 13));
        GuiArt.sprite(g, "combed_fleece", x + 53, y + 5, remaining, 14, 48, 24);
        GuiArt.reset(g);
        GuiArt.bobbin(g, x + 61, y + 49, progress, fleeceRgb);
        // A textured pedal rocks with the crank, restrained to a few pixels.
        g.pose().pushPose();
        g.pose().translate(x + 27, y + 78, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotation(Mth.sin(angle) * 0.08F));
        GuiArt.sprite(g, "beater", -14, 0, 35, 4, 112, 10);
        g.pose().popPose();
    }

    private static void drawStrand(GuiGraphics g, int sx, int sy, int ex, int ey, int deviation, int fleeceRgb) {
        float sag = deviation < 0 ? Math.min(7, -deviation / 240F) : 0;
        int color = 0xFF000000 | Panels.darken(fleeceRgb, 0.88F);
        // One fine thread is intentional geometry, rather than a substitute for a material sprite.
        float lastX = sx, lastY = sy;
        for (int i = 1; i <= 8; i++) {
            float t = i / 8F;
            float nx = Mth.lerp(t, sx, ex) - sag * Mth.sin(t * Mth.PI);
            float ny = Mth.lerp(t, sy, ey);
            Panels.line(g, lastX, lastY, nx, ny, color);
            lastX = nx; lastY = ny;
        }
    }

    private static void drawCarders(GuiGraphics g, int x, int y, int w, int h, float progress, int fleeceRgb) {
        GuiArt.frame(g, "inset", x, y, w, h);
        float sweep = ClientConfig.REDUCED_MOTION.get() ? 0 : Mth.sin(progress * Mth.PI * 12) * 10;
        int cx = x + w / 2;
        GuiArt.sprite(g, "carder", cx - 39, y + 22, 78, 18, 64, 18);
        GuiArt.tint(g, fleeceRgb, 1);
        GuiArt.sprite(g, "fleece", cx - 32, y + 8, 64, 23, 48, 24);
        GuiArt.tint(g, fleeceRgb, progress);
        GuiArt.sprite(g, "combed_fleece", cx - 32, y + 8, 64, 23, 48, 24);
        GuiArt.reset(g);
        GuiArt.sprite(g, "carder", cx - 39 + Math.round(sweep), y + 1, 78, 18, 64, 18);
    }

    /** Pointer: the whole panel acts as the large Card/Feed button. */
    public boolean contains(double mx, double my, int x, int y) {
        return mx >= x && mx < x + WIDTH && my >= y && my < y + HEIGHT;
    }
}
