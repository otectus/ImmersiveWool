package com.otectus.immersivewool.compat.extrasteps;

import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Server-side colour lookup for imported Extra Steps materials. Exact matches only: the vanilla firework colours (what
 * Extra Steps writes for sheared sheep) and the Extra Steps {@code GenericColors} palette (snapshot 42c555e). No
 * client class of either mod is referenced. A value that is in neither table is a custom colour.
 */
public final class ExternalColors {
    /** Extra Steps GenericColors, in DyeColor order (values copied as data from the inspected snapshot). */
    private static final int[] EXTRA_STEPS_PALETTE = {
            0xFFFFFF, // white
            0xF9801D, // orange
            0xC74EBD, // magenta
            0x3AB3DA, // light_blue
            0xFFE000, // yellow
            0x80C71F, // lime
            0xF38BAA, // pink
            0x474F52, // gray
            0x9D9D97, // light_gray
            0x169C9C, // cyan
            0x8932B8, // purple
            0x3C44AA, // blue
            0x5C3A21, // brown
            0x4B6311, // green
            0xB02E26, // red
            0x0F0F0F  // black
    };
    private static final Map<Integer, DyeColor> EXACT = new HashMap<>();
    private static final String COLLISIONS;

    static {
        StringBuilder collisions = new StringBuilder();
        for (DyeColor color : DyeColor.values()) {
            add(color.getFireworkColor() & 0xFFFFFF, color, collisions);
            add(EXTRA_STEPS_PALETTE[color.getId()], color, collisions);
        }
        COLLISIONS = collisions.toString();
    }

    private static void add(int rgb, DyeColor color, StringBuilder collisions) {
        DyeColor previous = EXACT.putIfAbsent(rgb, color);
        if (previous != null && previous != color) {
            collisions.append(String.format("#%06X is both %s and %s; ", rgb, previous.getName(), color.getName()));
        }
    }

    /** Collision report from building the tables; empty when every value names exactly one colour. */
    public static String collisions() {
        return COLLISIONS;
    }

    /** The vanilla colour an RGB value names exactly, or null for a custom colour. */
    @Nullable
    public static DyeColor exact(int rgb) {
        return EXACT.get(rgb & 0xFFFFFF);
    }

    /** Nearest palette colour by squared RGB distance; ties resolve to the lowest dye id. Used only when allowed. */
    public static DyeColor nearest(int rgb) {
        int r1 = (rgb >> 16) & 0xFF;
        int g1 = (rgb >> 8) & 0xFF;
        int b1 = rgb & 0xFF;
        DyeColor best = DyeColor.WHITE;
        long bestDistance = Long.MAX_VALUE;
        for (DyeColor color : DyeColor.values()) {
            int c = EXTRA_STEPS_PALETTE[color.getId()];
            long dr = r1 - ((c >> 16) & 0xFF);
            long dg = g1 - ((c >> 8) & 0xFF);
            long db = b1 - (c & 0xFF);
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best;
    }

    public static int paletteColor(DyeColor color) {
        return EXTRA_STEPS_PALETTE[color.getId()];
    }

    private ExternalColors() {}
}
