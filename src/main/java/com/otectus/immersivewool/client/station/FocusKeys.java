package com.otectus.immersivewool.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivewool.client.KeyBindings;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.IKeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Rebindable hands-on workstation keybindings active only while StationFocus is open.
 * Uses a dedicated {@link IKeyConflictContext} so focus controls share WASD/Space cleanly
 * without conflicting with in-world movement.
 */
public final class FocusKeys {
    public static final IKeyConflictContext FOCUS_CONTEXT = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return StationFocus.isActive();
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };

    public static final KeyMapping PRIMARY = bind("key.immersive_wool.focus_primary", GLFW.GLFW_KEY_SPACE);
    public static final KeyMapping SECONDARY = bind("key.immersive_wool.focus_secondary", GLFW.GLFW_KEY_R);
    public static final KeyMapping LEFT = bind("key.immersive_wool.focus_left", GLFW.GLFW_KEY_A);
    public static final KeyMapping RIGHT = bind("key.immersive_wool.focus_right", GLFW.GLFW_KEY_D);
    public static final KeyMapping OUT = bind("key.immersive_wool.focus_out", GLFW.GLFW_KEY_W);
    public static final KeyMapping IN = bind("key.immersive_wool.focus_in", GLFW.GLFW_KEY_S);
    public static final KeyMapping REPEAT = bind("key.immersive_wool.focus_repeat", GLFW.GLFW_KEY_F);
    public static final KeyMapping SWAP = bind("key.immersive_wool.focus_swap", GLFW.GLFW_KEY_Q);
    public static final KeyMapping BOOK = bind("key.immersive_wool.focus_book", GLFW.GLFW_KEY_B);
    public static final KeyMapping SWITCH_STATION = bind("key.immersive_wool.focus_switch_station", GLFW.GLFW_KEY_TAB);
    public static final KeyMapping CAMERA_MODE = bind("key.immersive_wool.focus_camera_mode", GLFW.GLFW_KEY_V);
    public static final KeyMapping CLASSIC_MENU = bind("key.immersive_wool.focus_classic_menu", GLFW.GLFW_KEY_G);

    private static KeyMapping bind(String name, int keyCode) {
        return new KeyMapping(name, FOCUS_CONTEXT, InputConstants.Type.KEYSYM, keyCode, KeyBindings.CATEGORY);
    }

    public static KeyMapping[] all() {
        return new KeyMapping[]{
                PRIMARY, SECONDARY, LEFT, RIGHT, OUT, IN,
                REPEAT, SWAP, BOOK, SWITCH_STATION, CAMERA_MODE, CLASSIC_MENU
        };
    }

    public static boolean matches(KeyMapping mapping, int keyCode, int scanCode) {
        return mapping.matches(keyCode, scanCode);
    }

    private FocusKeys() {}
}
