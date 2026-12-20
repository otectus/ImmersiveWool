package com.otectus.immersivewool.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.job.Operation;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.IKeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Rebindable session controls. Spinning and weaving use separate conflict contexts, so the same key (Space by default)
 * can mean Card/Feed at the wheel and Pack at the loom without a false conflict warning. Screens show the bound key.
 */
public final class KeyBindings {
    public static final String CATEGORY = "key.categories.immersive_wool";

    public static final IKeyConflictContext SPINNING = new SessionContext(Operation.SPINNING);
    public static final IKeyConflictContext WEAVING = new SessionContext(Operation.WEAVING);

    public static final KeyMapping CARD_FEED = new KeyMapping("key.immersive_wool.card_feed", SPINNING,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_SPACE, CATEGORY);
    public static final KeyMapping SHUTTLE_LEFT = new KeyMapping("key.immersive_wool.shuttle_left", WEAVING,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_A, CATEGORY);
    public static final KeyMapping SHUTTLE_RIGHT = new KeyMapping("key.immersive_wool.shuttle_right", WEAVING,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_D, CATEGORY);
    public static final KeyMapping PACK = new KeyMapping("key.immersive_wool.pack", WEAVING,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_SPACE, CATEGORY);
    public static final KeyMapping WORK = new KeyMapping("key.immersive_wool.work", WEAVING,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_W, CATEGORY);
    public static final KeyMapping HELP = new KeyMapping("key.immersive_wool.help", net.minecraftforge.client.settings.KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    public static KeyMapping[] all() {
        KeyMapping[] legacy = new KeyMapping[]{CARD_FEED, SHUTTLE_LEFT, SHUTTLE_RIGHT, PACK, WORK, HELP};
        KeyMapping[] focus = com.otectus.immersivewool.client.station.FocusKeys.all();
        KeyMapping[] combined = new KeyMapping[legacy.length + focus.length];
        System.arraycopy(legacy, 0, combined, 0, legacy.length);
        System.arraycopy(focus, 0, combined, legacy.length, focus.length);
        return combined;
    }

    private record SessionContext(Operation operation) implements IKeyConflictContext {
        @Override
        public boolean isActive() {
            ClientSession session = ClientSession.current();
            return session != null && session.operation() == operation;
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    }

    private KeyBindings() {}
}
