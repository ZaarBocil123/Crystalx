package id.kult.client.gui;

import net.minecraft.client.gui.DrawContext;

/** Palet warna Natal KultClient. */
public final class Theme {
    public static final int RED = 0xFFC62828;
    public static final int RED_DARK = 0xFF8E0000;
    public static final int GREEN = 0xFF2E7D32;
    public static final int GREEN_LIGHT = 0xFF43A047;
    public static final int GOLD = 0xFFFFD54F;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int TEXT_OFF = 0xFFB0BEC5;
    public static final int PANEL = 0xE0101A14;

    private static final int[] FESTIVE = {RED, GREEN_LIGHT, GOLD};

    private Theme() {}

    /** Warna bergantian merah-hijau-emas yang bergerak pelan. */
    public static int festive(int index) {
        long t = System.currentTimeMillis() / 400;
        return FESTIVE[(int) ((index + t) % FESTIVE.length)];
    }

    /** Garis permen tongkat (candy cane) merah-putih yang beranimasi. */
    public static void candyStripe(DrawContext ctx, int x, int y, int w, int h) {
        int shift = (int) ((System.currentTimeMillis() / 120) % 12);
        for (int i = -12; i < w; i += 6) {
            int sx = Math.max(x, x + i + shift);
            int ex = Math.min(x + w, x + i + shift + 6);
            if (ex <= sx) continue;
            int idx = Math.floorMod((i + 12) / 6, 2);
            ctx.fill(sx, y, ex, y + h, idx == 0 ? RED : WHITE);
        }
    }
}
