package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.blockentity.WeaversLoomBlockEntity;
import com.otectus.immersivewool.client.StationNotices;
import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.network.packet.LoomOffersPacket;
import com.otectus.immersivewool.registry.ModSounds;
import com.otectus.immersivewool.work.WorkAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Physical pattern book opened over the Weaver's Loom focus view.
 * Renders cleanly inside FocusScreen without tearing down focus lease or mouse capture.
 */
public final class LoomPatternBook {
    private boolean open;
    private int scrollOffset;
    private int selectedIdx;

    public boolean isOpen() {
        return open;
    }

    public void toggle(WeaversLoomBlockEntity loom) {
        open = !open;
        if (open) {
            WorkSounds.playAt(loom.getBlockPos(), ModSounds.BOOK_PAGE.get(), 0.50f, 1.05f);
            LoomOffersPacket pkt = ClientWork.loomOffers(loom.getBlockPos());
            if (pkt != null) {
                selectedIdx = Math.max(0, Math.min(pkt.offers().size() - 1, pkt.selectedIndex()));
            }
        }
    }

    public void close() {
        open = false;
    }

    public void render(WeaversLoomBlockEntity loom, GuiGraphics gfx, int screenW, int screenH) {
        if (!open) return;
        LoomOffersPacket pkt = ClientWork.loomOffers(loom.getBlockPos());
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        int w = Math.min(screenW - 20, 304);
        int h = Math.min(screenH - 28, 196);
        int x0 = (screenW - w) / 2;
        int y0 = (screenH - h) / 2;

        // Leather cover + warm parchment double-page spread
        gfx.fill(x0 - 4, y0 - 4, x0 + w + 4, y0 + h + 4, 0xFF4A2E1B);
        gfx.fill(x0, y0, x0 + w, y0 + h, 0xFFE9DEC7);
        gfx.fill(x0 + w / 2 - 1, y0 + 4, x0 + w / 2 + 1, y0 + h - 4, 0xFFB8A487);

        gfx.drawString(font, Component.translatable("immersive_wool.book.title"), x0 + 10, y0 + 8, 0x3D2614, false);

        if (pkt == null || pkt.offers().isEmpty()) {
            gfx.drawString(font, Component.translatable("immersive_wool.book.empty"), x0 + 10, y0 + 28, 0x6A543E, false);
            return;
        }

        List<LoomOffersPacket.Offer> offers = pkt.offers();
        selectedIdx = Math.max(0, Math.min(offers.size() - 1, selectedIdx));
        int listH = h - 32;
        int rowH = 20;
        int visibleRows = Math.max(1, listH / rowH);
        if (selectedIdx < scrollOffset) scrollOffset = selectedIdx;
        if (selectedIdx >= scrollOffset + visibleRows) scrollOffset = selectedIdx - visibleRows + 1;

        int leftW = w / 2 - 14;
        for (int row = 0; row < visibleRows; row++) {
            int idx = scrollOffset + row;
            if (idx >= offers.size()) break;
            LoomOffersPacket.Offer offer = offers.get(idx);
            int rx = x0 + 8;
            int ry = y0 + 22 + row * rowH;
            boolean sel = idx == selectedIdx;
            gfx.fill(rx, ry, rx + leftW, ry + rowH - 2, sel ? 0xFFCDB996 : 0xFFDCCEA9);
            gfx.renderItem(offer.output(), rx + 2, ry + 1);
            String label = offer.output().getHoverName().getString();
            if (font.width(label) > leftW - 44) {
                label = font.plainSubstrByWidth(label, leftW - 48) + "..";
            }
            int txtColor = offer.canCraft() ? 0x264818 : 0x6A4E38;
            gfx.drawString(font, label, rx + 22, ry + 5, txtColor, false);
            String avail = offer.availableMain() + "/" + offer.mainNeed();
            gfx.drawString(font, avail, rx + leftW - font.width(avail) - 4, ry + 5, offer.canCraft() ? 0x2C681B : 0x8F4030, false);
        }

        // Right page: details & weave style selector
        LoomOffersPacket.Offer chosen = offers.get(selectedIdx);
        int rx = x0 + w / 2 + 10;
        int rw = w / 2 - 18;
        gfx.drawString(font, Component.translatable("immersive_wool.book.recipe_preview"), rx, y0 + 8, 0x3D2614, false);
        gfx.renderItem(chosen.mainInput(), rx + 4, y0 + 24);
        gfx.drawString(font, chosen.mainNeed() + "x " + chosen.mainInput().getHoverName().getString(), rx + 24, y0 + 28, 0x3D2614, false);
        gfx.renderItem(chosen.output(), rx + 4, y0 + 48);
        gfx.drawString(font, chosen.output().getCount() + "x " + chosen.output().getHoverName().getString(), rx + 24, y0 + 52, 0x224418, false);

        gfx.drawString(font, Component.translatable("immersive_wool.book.weave_style"), rx, y0 + 74, 0x3D2614, false);
        HandsOnWeaving.WeaveStyle[] styles = HandsOnWeaving.WeaveStyle.values();
        for (int i = 0; i < styles.length; i++) {
            int sy = y0 + 86 + i * 19;
            boolean activeStyle = pkt.weaveStyleOrdinal() == styles[i].ordinal();
            gfx.fill(rx, sy, rx + rw, sy + 16, activeStyle ? 0xFF6B8A4E : 0xFFD2C1A1);
            Component styleText = Component.translatable("immersive_wool.style." + styles[i].name().toLowerCase(java.util.Locale.ROOT));
            gfx.drawString(font, styleText, rx + 6, sy + 4, activeStyle ? 0xFFFFFFFF : 0x3D2614, false);
        }

        // Mix grades toggle
        int my = y0 + 146;
        gfx.fill(rx, my, rx + rw, my + 16, pkt.mixGrades() ? 0xFF5D7B98 : 0xFFD2C1A1);
        gfx.drawString(font, Component.translatable("immersive_wool.book.mix_grades",
                Component.translatable(pkt.mixGrades() ? "options.on" : "options.off")),
                rx + 6, my + 4, pkt.mixGrades() ? 0xFFFFFFFF : 0x3D2614, false);

        // Apply/dress button
        int by = y0 + h - 24;
        gfx.fill(rx, by, rx + rw, by + 18, 0xFF5B3F22);
        Component applyLabel = Component.translatable("immersive_wool.book.apply");
        gfx.drawString(font, applyLabel, rx + (rw - font.width(applyLabel)) / 2, by + 5, 0xFFF7EFE0, false);
    }

    public boolean onMouseDown(WeaversLoomBlockEntity loom, int screenW, int screenH, double mx, double my, int button) {
        if (!open) return false;
        int w = Math.min(screenW - 20, 304);
        int h = Math.min(screenH - 28, 196);
        int x0 = (screenW - w) / 2;
        int y0 = (screenH - h) / 2;

        if (mx < x0 - 4 || mx > x0 + w + 4 || my < y0 - 4 || my > y0 + h + 4) {
            close();
            return true;
        }

        LoomOffersPacket pkt = ClientWork.loomOffers(loom.getBlockPos());
        if (pkt == null || pkt.offers().isEmpty()) {
            close();
            return true;
        }

        List<LoomOffersPacket.Offer> offers = pkt.offers();
        int leftW = w / 2 - 14;
        int rowH = 20;
        int visibleRows = Math.max(1, (h - 32) / rowH);
        for (int row = 0; row < visibleRows; row++) {
            int idx = scrollOffset + row;
            if (idx >= offers.size()) break;
            int rx = x0 + 8;
            int ry = y0 + 22 + row * rowH;
            if (mx >= rx && mx <= rx + leftW && my >= ry && my <= ry + rowH - 2) {
                selectedIdx = idx;
                applySelectedPattern(loom, offers.get(idx), false);
                return true;
            }
        }

        int rx = x0 + w / 2 + 10;
        int rw = w / 2 - 18;
        HandsOnWeaving.WeaveStyle[] styles = HandsOnWeaving.WeaveStyle.values();
        for (int i = 0; i < styles.length; i++) {
            int sy = y0 + 86 + i * 19;
            if (mx >= rx && mx <= rx + rw && my >= sy && my <= sy + 16) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SELECT_STYLE, styles[i].ordinal());
                return true;
            }
        }

        int myY = y0 + 146;
        if (mx >= rx && mx <= rx + rw && my >= myY && my <= myY + 16) {
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SELECT_STYLE, -1);
            return true;
        }

        int by = y0 + h - 24;
        if (mx >= rx && mx <= rx + rw && my >= by && my <= by + 18) {
            applySelectedPattern(loom, offers.get(selectedIdx), true);
            return true;
        }
        return true;
    }

    public boolean onScroll(WeaversLoomBlockEntity loom, double delta) {
        if (!open) return false;
        LoomOffersPacket pkt = ClientWork.loomOffers(loom.getBlockPos());
        if (pkt == null || pkt.offers().isEmpty()) return true;
        int dir = delta < 0 ? 1 : -1;
        scrollOffset = Math.max(0, Math.min(Math.max(0, pkt.offers().size() - 5), scrollOffset + dir));
        return true;
    }

    public boolean onKeyPress(WeaversLoomBlockEntity loom, int keyCode, int scanCode) {
        if (!open) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || FocusKeys.matches(FocusKeys.BOOK, keyCode, scanCode)) {
            close();
            return true;
        }
        LoomOffersPacket pkt = ClientWork.loomOffers(loom.getBlockPos());
        if (pkt == null || pkt.offers().isEmpty()) return true;
        List<LoomOffersPacket.Offer> offers = pkt.offers();

        if (keyCode == GLFW.GLFW_KEY_UP || FocusKeys.matches(FocusKeys.OUT, keyCode, scanCode)) {
            selectedIdx = Math.max(0, selectedIdx - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN || FocusKeys.matches(FocusKeys.IN, keyCode, scanCode)) {
            selectedIdx = Math.min(offers.size() - 1, selectedIdx + 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT || FocusKeys.matches(FocusKeys.LEFT, keyCode, scanCode)) {
            int prev = (pkt.weaveStyleOrdinal() + 2) % HandsOnWeaving.WeaveStyle.values().length;
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SELECT_STYLE, prev);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || FocusKeys.matches(FocusKeys.RIGHT, keyCode, scanCode)) {
            int next = (pkt.weaveStyleOrdinal() + 1) % HandsOnWeaving.WeaveStyle.values().length;
            ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SELECT_STYLE, next);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || FocusKeys.matches(FocusKeys.PRIMARY, keyCode, scanCode)) {
            applySelectedPattern(loom, offers.get(selectedIdx), true);
            return true;
        }
        return true;
    }

    private void applySelectedPattern(WeaversLoomBlockEntity loom, @Nullable LoomOffersPacket.Offer offer, boolean closeAndSeat) {
        if (offer == null) return;
        ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_SELECT_PATTERN, 0,
                0f, 0f, 0f, 0f, offer.recipeId());
        if (closeAndSeat) {
            if (!loom.hlActive() && loom.view() == null) {
                ClientWork.send(loom.getBlockPos(), loom.instanceId(), WorkAction.LOOM_PLACE_SPOOL, 0);
            }
            close();
            StationNotices.pushComponent(offer.output().getHoverName(), false);
        }
    }
}
