package com.otectus.immersivewool.client.station;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Transparent non-pausing input overlay while the player operates a station in world view.
 * Leaves the full world view, health, hunger, and hotbar visible.
 */
public final class FocusScreen extends Screen {
    public FocusScreen() {
        super(Component.empty());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void onClose() {
        StationFocus.exit("screen_closed", true);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        StationFocus.cursor().setPointer(mouseX, mouseY);
        StationBlockEntity station = StationFocus.focusedStation();
        if (station == null) return;
        WorkHud.render(gfx, this.width, this.height, station, StationFocus.behavior(), StationFocus.cursor(), partialTick);
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        WorldViewInput.onMouseMove(StationFocus.behavior(), StationFocus.focusedStation(), StationFocus.cursor(), mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (WorldViewInput.onMouseDown(StationFocus.behavior(), StationFocus.focusedStation(), StationFocus.cursor(), mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (WorldViewInput.onMouseDrag(StationFocus.behavior(), StationFocus.focusedStation(), StationFocus.cursor(), mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (WorldViewInput.onMouseUp(StationFocus.behavior(), StationFocus.focusedStation(), StationFocus.cursor(), mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (WorldViewInput.onMouseScroll(StationFocus.behavior(), StationFocus.focusedStation(), StationFocus.cursor(), mouseX, mouseY, delta)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (WorldViewInput.onKeyPress(StationFocus.behavior(), StationFocus.focusedStation(), keyCode, scanCode)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (WorldViewInput.onKeyRelease(StationFocus.behavior(), StationFocus.focusedStation(), keyCode, scanCode)) {
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }
}
