package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.client.KeyBindings;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.minigame.WeavingSimulation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The weave-and-pack session panel. The loom explains the action: warp threads part into the shed (the opening
 * between the threads), the shuttle waits at the side it must be sent from, the beater swings toward the fell and its
 * target is hatched, and cloth grows row by row (a missed shuttle shows a loose row). Large buttons under the loom
 * are pointer equivalents for every action, labelled with the bound keys.
 */
public final class WeavingView {
    public static final int WIDTH = 288;
    public static final int HEIGHT = 112;
    private static final int BUTTON_Y = 94;
    private static final int BUTTON_H = 15;

    private ClientSession lastSession;
    private int visualRow = -1;
    private int sentAt = -1, packedAt = -1;

    public void tick(ClientSession session) {
        WeavingSimulation sim = (WeavingSimulation) session.sim();
        int row = Math.min(sim.rowAt(sim.step()), sim.params().rows() - 1);
        if (lastSession != session || row != visualRow) {
            lastSession = session;
            visualRow = row;
            sentAt = packedAt = -1;
        }
        if (sim.shuttleCredit(row) > 0 && sentAt < 0) sentAt = sim.step();
        if (sim.packCredit(row) != WeavingSimulation.PENDING && packedAt < 0) packedAt = sim.step();
    }

    public void render(GuiGraphics g, Font font, ClientSession session, int x, int y, int yarnRgb, double mouseX, double mouseY, float partialTick) {
        WeavingSimulation sim = (WeavingSimulation) session.sim();
        Panels.inset(g, x, y, WIDTH, HEIGHT);
        int step = sim.step();
        int rows = sim.params().rows();
        int row = sim.rowAt(step);
        int t = sim.tickInRow(step);
        boolean finishing = step >= sim.params().scoredTicks();
        boolean moving = !session.paused() && !session.ended() && session.countIn() == 0;
        float fraction = moving ? partialTick : 0;
        boolean reduced = ClientConfig.REDUCED_MOTION.get();
        int lx = x + 4, ly = y + 4, lw = 128, lh = 86;
        int sideRow = Math.min(row, rows - 1);
        int resolvedRows = 0;
        for (int r = 0; r < rows; r++) if (sim.packCredit(r) != WeavingSimulation.PENDING) resolvedRows++;
        int clothRowH = Math.max(2, Math.min(6, 48 / rows));
        int clothHeight = resolvedRows * clothRowH;
        int fell = ly + 75 - clothHeight;
        boolean shedOpen = !finishing && t >= sim.shuttleOpen(sideRow) - 2 && t <= sim.shuttleClose(sideRow) + 2;
        // Two authored sets of warp threads separate into the shed; the frame stays still.
        GuiArt.tint(g, yarnRgb, 1);
        for (int parity = 0; parity < 2; parity++) {
            int shift = shedOpen && !reduced ? (parity == 0 ? -1 : 1) : 0;
            GuiArt.sprite(g, "warp_" + parity, lx + 8 + shift, ly + 15, 112, Math.max(8, fell - ly - 15), 112, 64);
        }
        GuiArt.reset(g);
        if (!finishing) {
            GuiArt.cloth(g, lx + 8, fell, 112, clothHeight, yarnRgb);
            for (int r = 0; r < resolvedRows; r++) if (sim.looseRow(r)) {
                int ry = ly + 75 - (r + 1) * clothRowH;
                // A loose weft remains a visibly sagging thread across the textured cloth.
                Panels.line(g, lx + 8, ry, lx + 64, ry + 2, 0xFF000000 | Panels.darken(yarnRgb, .55F));
                Panels.line(g, lx + 64, ry + 2, lx + 120, ry, 0xFF000000 | Panels.darken(yarnRgb, .55F));
            }
        } else {
            float fold = reduced ? 1 : Mth.clamp((step - sim.params().scoredTicks() + fraction) / Math.max(1F, sim.params().finishTicks()), 0, 1);
            fold = fold * fold * (3 - 2 * fold);
            // Withdraw the flat sheet into the stack: retaining a full rectangular backing makes the folded
            // sprite read as a sticker. Only the remaining unrolled edge stays on the loom as the bundle forms.
            int remaining = Math.round(clothHeight * (1 - fold));
            GuiArt.cloth(g, lx + 8, ly + 75 - remaining, 112, remaining, yarnRgb);
            int stackW = Math.round(Mth.lerp(fold, 26, 42));
            int stackH = Math.round(Mth.lerp(fold, 20, 32));
            GuiArt.tint(g, yarnRgb, Math.min(1, fold * 2));
            GuiArt.sprite(g, "folded_cloth", lx + 64 - stackW / 2, ly + 76 - stackH, stackW, stackH, 32, 24);
            GuiArt.reset(g);
            g.drawCenteredString(font, Component.translatable("session.immersive_wool.weave.packing"), lx + 64, ly + 24, 0xFFE0A0);
        }
        GuiArt.sprite(g, "loom", lx, ly, lw, lh, 128, 86);
        if (!finishing) {
            int side = sim.expectedSide(sideRow);
            float travel = sentAt < 0 ? 0 : reduced ? 1 : Mth.clamp((step - sentAt + fraction) / 5F, 0, 1);
            travel = travel * travel * (3 - 2 * travel);
            float from = side == WeavingSimulation.LEFT ? lx + 5 : lx + 99;
            float to = side == WeavingSimulation.LEFT ? lx + 99 : lx + 5;
            int sx = Math.round(Mth.lerp(travel, from, to));
            if (sentAt >= 0) Panels.line(g, from + 12, ly + 39, sx + 12, ly + 39, 0xFF000000 | yarnRgb);
            GuiArt.sprite(g, "shuttle", sx, ly + 34, 24, 9, 24, 9);
            float beat = Mth.clamp((t + fraction - sim.shuttleClose(sideRow)) / Math.max(1F, sim.packIdeal(sideRow) - sim.shuttleClose(sideRow)), 0, 1);
            if (packedAt >= 0) beat = 1 - Mth.clamp((step - packedAt + fraction) / 6F, 0, 1);
            if (reduced || !moving) beat = 0;
            int by = Math.round(Mth.lerp(beat, ly + 17, Math.max(ly + 25, fell - 9)));
            GuiArt.target(g, lx + 8, fell - 3, 112, 3);
            GuiArt.sprite(g, "beater", lx + 8, by, 112, 10, 112, 10);
        }
        // Right panel: instruction, timing bar, row record.
        int px = x + 138;
        int pw = WIDTH - 142;
        if (session.paused()) {
            g.drawCenteredString(font, Component.translatable("session.immersive_wool.paused"), px + pw / 2, y + 20, 0xFFFF80);
        } else if (session.countIn() > 0) {
            g.drawCenteredString(font, Component.translatable("session.immersive_wool.count_in", (session.countIn() + 19) / 20), px + pw / 2, y + 14, 0xFFFF80);
            if (ClientConfig.SHOW_HINTS.get()) Panels.wrapped(g, font, Component.translatable("session.immersive_wool.weave.shed_teach"), px, y + 28, pw, 0xD0D0D0);
        } else if (!finishing) {
            boolean shuttlePhase = sim.shuttleCredit(sideRow) == WeavingSimulation.PENDING && t <= sim.shuttleClose(sideRow);
            Component instruction;
            if (shuttlePhase) {
                boolean left = sim.expectedSide(sideRow) == WeavingSimulation.LEFT;
                instruction = Component.translatable(left ? "session.immersive_wool.weave.send_left" : "session.immersive_wool.weave.send_right",
                        (ClientConfig.SINGLE_ACTION_WEAVING.get() ? KeyBindings.WORK : left ? KeyBindings.SHUTTLE_LEFT : KeyBindings.SHUTTLE_RIGHT).getTranslatedKeyMessage());
            } else if (sim.packCredit(sideRow) == WeavingSimulation.PENDING) {
                instruction = Component.translatable("session.immersive_wool.weave.pack", (ClientConfig.SINGLE_ACTION_WEAVING.get() ? KeyBindings.WORK : KeyBindings.PACK).getTranslatedKeyMessage());
            } else {
                instruction = Component.translatable("session.immersive_wool.weave.next_row");
            }
            int after = Panels.wrapped(g, font, instruction, px, y + 4, pw, 0xFFE0A0);
            // Window bar: the current action's window, its ideal tick and now.
            int open = shuttlePhase ? sim.shuttleOpen(sideRow) : sim.packOpen(sideRow);
            int close = shuttlePhase ? sim.shuttleClose(sideRow) : sim.packClose(sideRow);
            int idealTick = shuttlePhase ? sim.shuttleIdeal(sideRow) : sim.packIdeal(sideRow);
            int rowTicks = sim.params().rowTicks();
            int barY = after + 2;
            GuiArt.frame(g, "track", px, barY, pw, 10);
            int wx0 = px + open * pw / rowTicks;
            int wx1 = px + (close + 1) * pw / rowTicks;
            GuiArt.target(g, wx0, barY + 2, wx1 - wx0, 6);
            int ix = px + idealTick * pw / rowTicks;
            GuiArt.fill(g, ix, barY + 2, 1, 6, 0xFFF5AE);
            int nx = Mth.clamp(px + Math.round((t + fraction) * pw / rowTicks), px + 4, px + pw - 4);
            GuiArt.needle(g, nx, barY - 4, 18);
        }
        // Row record: one box per row with a symbol (text, not only colour).
        int boxY = y + 55;
        for (int r = 0; r < rows; r++) {
            int bx = px + (r % 8) * 16;
            int by = boxY + (r / 8) * 13;
            int score = sim.packCredit(r) == WeavingSimulation.PENDING || sim.shuttleCredit(r) == WeavingSimulation.PENDING ? -1 : sim.rowScore(r);
            String icon = score < 0 ? (r == row ? "current" : "pending") : score >= 8000 ? "good" : score >= 4000 ? "rough" : "bad";
            GuiArt.icon(g, icon, bx, by);
        }
        int legendEnd = Panels.wrapped(g, font, Component.translatable("session.immersive_wool.weave.rows"), px, boxY + (rows > 8 ? 27 : 14), pw, 0xB0B0B0);
        if (session.assist() > SimMath.ASSIST_NONE && legendEnd < y + BUTTON_Y - 9) {
            g.drawString(font, Component.translatable("session.immersive_wool.assist", String.format("%.2f", session.assist() / 1000.0)),
                    px, legendEnd, 0xA0C0FF, false);
        }
        renderButtons(g, font, session, x, y, mouseX, mouseY, !finishing);
    }

    private void renderButtons(GuiGraphics g, Font font, ClientSession session, int x, int y, double mx, double my, boolean enabled) {
        if (ClientConfig.SINGLE_ACTION_WEAVING.get()) {
            button(g, font, x + 6, y + BUTTON_Y, WIDTH - 12, Component.translatable("session.immersive_wool.weave.work_button",
                    KeyBindings.WORK.getTranslatedKeyMessage()), session.input.pointerWork, mx, my, enabled);
            return;
        }
        int w = (WIDTH - 16) / 3;
        button(g, font, x + 6, y + BUTTON_Y, w, Component.translatable("session.immersive_wool.weave.left_button",
                KeyBindings.SHUTTLE_LEFT.getTranslatedKeyMessage()), session.input.pointerLeft, mx, my, enabled);
        button(g, font, x + 8 + w, y + BUTTON_Y, w, Component.translatable("session.immersive_wool.weave.pack_button",
                KeyBindings.PACK.getTranslatedKeyMessage()), session.input.pointerPack, mx, my, enabled);
        button(g, font, x + 10 + 2 * w, y + BUTTON_Y, w, Component.translatable("session.immersive_wool.weave.right_button",
                KeyBindings.SHUTTLE_RIGHT.getTranslatedKeyMessage()), session.input.pointerRight, mx, my, enabled);
    }

    private static void button(GuiGraphics g, Font font, int bx, int by, int w, Component label, boolean down, double mx, double my, boolean enabled) {
        boolean hover = mx >= bx && mx < bx + w && my >= by && my < by + BUTTON_H;
        GuiArt.frame(g, !enabled ? "button_disabled" : down ? "button_down" : hover ? "button_hover" : "button", bx, by, w, BUTTON_H);
        g.drawCenteredString(font, label, bx + w / 2, by + 4, enabled ? 0xFFFFFF : 0xA6A092);
    }

    /** Pointer press/release on the action buttons; returns true if a button was hit. */
    public boolean pointer(ClientSession session, double mx, double my, int x, int y, boolean down) {
        if (!down) {
            session.input.pointerLeft = session.input.pointerRight = session.input.pointerPack = session.input.pointerWork = false;
            return false;
        }
        WeavingSimulation sim = (WeavingSimulation) session.sim();
        if (sim.step() >= sim.params().scoredTicks() || !ClientConfig.MOUSE_CONTROLS.get()) return false;
        if (my < y + BUTTON_Y || my >= y + BUTTON_Y + BUTTON_H) return false;
        if (ClientConfig.SINGLE_ACTION_WEAVING.get()) {
            if (mx >= x + 6 && mx < x + WIDTH - 6) {
                session.input.pointerWork = true;
                return true;
            }
            return false;
        }
        int w = (WIDTH - 16) / 3;
        if (mx >= x + 6 && mx < x + 6 + w) session.input.pointerLeft = true;
        else if (mx >= x + 8 + w && mx < x + 8 + 2 * w) session.input.pointerPack = true;
        else if (mx >= x + 10 + 2 * w && mx < x + 10 + 3 * w) session.input.pointerRight = true;
        else return false;
        return true;
    }
}
