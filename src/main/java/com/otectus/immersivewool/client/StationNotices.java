package com.otectus.immersivewool.client;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Transient localized notice toast shown cleanly above the station edge without cluttering the screen. */
public final class StationNotices {
    private static @Nullable Component currentText;
    private static boolean currentWarning;
    private static long expiresAtMs;

    private StationNotices() {}

    public static void push(String translationKey, String arg, boolean warning) {
        if (translationKey == null || translationKey.isEmpty()) return;
        currentText = (arg == null || arg.isEmpty())
                ? Component.translatable(translationKey)
                : Component.translatable(translationKey, arg);
        currentWarning = warning;
        expiresAtMs = System.currentTimeMillis() + 2800L;
    }

    public static void pushComponent(Component text, boolean warning) {
        currentText = text;
        currentWarning = warning;
        expiresAtMs = System.currentTimeMillis() + 2600L;
    }

    @Nullable
    public static Component active() {
        if (currentText == null) return null;
        if (System.currentTimeMillis() > expiresAtMs) {
            currentText = null;
            return null;
        }
        return currentText;
    }

    public static boolean isWarning() {
        return currentWarning;
    }

    public static void clear() {
        currentText = null;
        currentWarning = false;
        expiresAtMs = 0L;
    }
}
