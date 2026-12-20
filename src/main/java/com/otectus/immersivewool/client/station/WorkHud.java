package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.client.StationNotices;
import com.otectus.immersivewool.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Unobtrusive station HUD rendered over FocusScreen.
 *
 * <p>When {@link ClientConfig#SHOW_FOCUS_HINTS} is disabled, all instructional hints and
 * key prompts vanish so players can work strictly by watching the material itself.
 * Transient safety notices (e.g., busy station / reach limit) still render briefly.
 */
public final class WorkHud {
    private WorkHud() {}

    public static void render(GuiGraphics gfx, int screenW, int screenH,
                              StationBlockEntity station, @Nullable StationBehavior behavior,
                              FocusCursor cursor, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        boolean showHints = ClientConfig.getBoolean(ClientConfig.SHOW_FOCUS_HINTS, true);

        if (behavior != null) {
            behavior.renderOverlay(station, gfx, screenW, screenH, partialTick);
        }

        boolean bookOpen = behavior instanceof LoomBehavior lb && lb.isBookOpen();

        if (!bookOpen) {
            cursor.renderReticle(gfx, screenW, screenH, showHints);
        }

        Component notice = StationNotices.active();
        if (notice != null && (!bookOpen || StationNotices.isWarning())) {
            int nw = font.width(notice);
            int nx = (screenW - nw) / 2;
            int ny = 28;
            int bg = StationNotices.isWarning() ? 0xB84A1414 : 0xB018241C;
            int fg = StationNotices.isWarning() ? 0xFFFFD8D0 : 0xFFE9F5E4;
            gfx.fill(nx - 6, ny - 3, nx + nw + 6, ny + 11, bg);
            gfx.drawString(font, notice, nx, ny, fg, false);
        }

        if (showHints && behavior != null && !bookOpen) {
            Component hint = behavior.activeHint(station);
            if (hint != null && !hint.getString().isEmpty()) {
                int hw = font.width(hint);
                int hx = (screenW - hw) / 2;
                int hy = screenH - 74;
                gfx.fill(hx - 6, hy - 3, hx + hw + 6, hy + 11, 0x9815120E);
                gfx.drawString(font, hint, hx, hy, 0xFFF3ECE0, false);
            }
        }

        if (showHints) {
            var mode = ClientConfig.get(ClientConfig.FOCUS_CAMERA_MODE, ClientConfig.FocusCameraMode.CINEMATIC);
            String modeKey = switch (mode) {
                case CINEMATIC -> "immersive_wool.camera.cinematic";
                case REDUCED_MOTION -> "immersive_wool.camera.reduced";
                case STATIONARY -> "immersive_wool.camera.stationary";
            };
            Component footer = Component.translatable(
                    "immersive_wool.focus.footer",
                    FocusKeys.CAMERA_MODE.getTranslatedKeyMessage(),
                    Component.translatable(modeKey),
                    FocusKeys.CLASSIC_MENU.getTranslatedKeyMessage()
            );
            int fw = font.width(footer);
            gfx.fill(6, 6, 14 + fw, 20, 0x80100E0B);
            gfx.drawString(font, footer, 10, 9, 0xFFD8D0C4, false);
        }
    }
}
