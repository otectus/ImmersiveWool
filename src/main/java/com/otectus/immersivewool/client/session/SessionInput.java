package com.otectus.immersivewool.client.session;

import com.otectus.immersivewool.client.KeyBindings;
import com.otectus.immersivewool.config.ClientConfig;
import com.otectus.immersivewool.minigame.InputBits;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import com.otectus.immersivewool.minigame.TextileSimulation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Held control state for a session screen: keys, mouse and on-screen buttons, in hold or toggle mode. Losing window
 * focus releases everything; a pause clears it as well, so no held input carries across.
 */
public final class SessionInput {
    /**
     * Set only by the test-only smoke agent, whose input comes from code rather than the keyboard: window focus then
     * does not gate it. Always false in play, where losing focus releases every held control.
     */
    public static boolean automationDriven;

    private boolean main;
    private boolean mainToggled;
    private boolean left;
    private boolean right;
    private boolean pack;
    private boolean work;
    // Pointer-held controls (mouse or on-screen buttons)
    public boolean pointerMain;
    public boolean pointerLeft;
    public boolean pointerRight;
    public boolean pointerPack;
    public boolean pointerWork;

    public boolean keyPressed(int keyCode, int scanCode) {
        return set(keyCode, scanCode, true);
    }

    public boolean keyReleased(int keyCode, int scanCode) {
        return set(keyCode, scanCode, false);
    }

    private boolean set(int keyCode, int scanCode, boolean down) {
        boolean handled = false;
        if (matches(KeyBindings.CARD_FEED, keyCode, scanCode)) {
            if (toggleMode()) {
                if (down && !main) mainToggled = !mainToggled;
            }
            main = down;
            handled = true;
        }
        if (matches(KeyBindings.SHUTTLE_LEFT, keyCode, scanCode)) {
            left = down;
            handled = true;
        }
        if (matches(KeyBindings.SHUTTLE_RIGHT, keyCode, scanCode)) {
            right = down;
            handled = true;
        }
        if (matches(KeyBindings.PACK, keyCode, scanCode)) {
            pack = down;
            handled = true;
        }
        if (matches(KeyBindings.WORK, keyCode, scanCode)) {
            work = down;
            handled = true;
        }
        return handled;
    }

    private static boolean matches(KeyMapping mapping, int keyCode, int scanCode) {
        return mapping.matches(keyCode, scanCode);
    }

    public void togglePointerMain(boolean down) {
        if (toggleMode()) {
            if (down) mainToggled = !mainToggled;
        } else {
            pointerMain = down;
        }
    }

    private static boolean toggleMode() {
        return ClientConfig.HOLD_MODE.get() == ClientConfig.HoldMode.TOGGLE;
    }

    public void release() {
        main = mainToggled = left = right = pack = work = false;
        pointerMain = pointerLeft = pointerRight = pointerPack = pointerWork = false;
    }

    /** The frame for the next step of a simulation. */
    public int bits(TextileSimulation sim) {
        if (!automationDriven && !Minecraft.getInstance().isWindowActive()) {
            release();
            return InputBits.NONE;
        }
        if (sim instanceof SpinningSimulation spin) {
            boolean active = toggleMode() ? mainToggled : (main || pointerMain);
            if (!active) return InputBits.NONE;
            return spin.phase() == SpinningSimulation.PHASE_CARDING ? InputBits.CARD : InputBits.FEED;
        }
        if (ClientConfig.SINGLE_ACTION_WEAVING.get()) {
            return work || pointerWork || pointerMain ? InputBits.WORK : InputBits.NONE;
        }
        int bits = InputBits.NONE;
        if (left || pointerLeft) bits |= InputBits.SHUTTLE_LEFT;
        if (right || pointerRight) bits |= InputBits.SHUTTLE_RIGHT;
        if (pack || pointerPack) bits |= InputBits.PACK;
        return bits;
    }

    public boolean mainHeld() {
        return toggleMode() ? mainToggled : (main || pointerMain);
    }
}
