package com.example.vanillaglow.sky;

import com.example.vanillaglow.VGConfig;

/**
 * Palet warna per waktu hari (pagi, siang, sore, malam) dengan transisi halus mengikuti tick dunia.
 * Logika murni tanpa render, dipakai untuk warna horizon langit dan tint awan.
 * Titik kunci (tick Minecraft): siang 6000, sore 12500, malam 18000, pagi 23500.
 */
public final class SkyPalette {
    private SkyPalette() {}

    private static final int[] KEY = {6000, 12500, 18000, 23500};   // urutan: siang, sore, malam, pagi

    /** Hasil parse config, dibuat sekali (config tidak di-reload saat jalan). */
    public static final float[][] HORIZON = new float[4][];   // pagi, siang, sore, malam
    public static final float[][] CLOUD = new float[4][];
    public static final float[] CLOUD_FADE = new float[4];
    private static boolean built;

    private static void build(VGConfig c) {
        if (built) return;
        built = true;
        HORIZON[0] = hex(c.horizonMorning, 0xFFB48C); HORIZON[1] = hex(c.horizonDay, 0xBFE0FF);
        HORIZON[2] = hex(c.horizonEvening, 0xFF9468); HORIZON[3] = hex(c.horizonNight, 0x1A2150);
        CLOUD[0] = hex(c.cloudMorning, 0xFFE3D2); CLOUD[1] = hex(c.cloudDay, 0xF4F8FF);
        CLOUD[2] = hex(c.cloudEvening, 0xFFC2B0); CLOUD[3] = hex(c.cloudNight, 0x5C6399);
        CLOUD_FADE[0] = c.cloudFadeMorning; CLOUD_FADE[1] = c.cloudFadeDay;
        CLOUD_FADE[2] = c.cloudFadeEvening; CLOUD_FADE[3] = c.cloudFadeNight;
    }

    public static void ensure(VGConfig c) { build(c); }

    /** "#RRGGBB" atau "RRGGBB" -> {r,g,b} 0..1; fallback kalau format salah. */
    static float[] hex(String s, int fallback) {
        int v = fallback;
        try {
            if (s != null) {
                String t = s.trim();
                if (t.startsWith("#")) t = t.substring(1);
                if (t.length() == 6) v = Integer.parseInt(t, 16);
            }
        } catch (NumberFormatException ignored) {}
        return new float[]{((v >> 16) & 255) / 255f, ((v >> 8) & 255) / 255f, (v & 255) / 255f};
    }

    /** Posisi antar dua titik kunci: indeks segmen dan pecahan halus 0..1. */
    private static float locate(int dayTick, int[] seg) {
        int t = ((dayTick % 24000) + 24000) % 24000;
        if (t < KEY[0]) t += 24000;                       // 0..5999 = lanjutan dari "pagi" (kunci terakhir)
        int i = 3;
        for (int k = 0; k < 3; k++) if (t >= KEY[k] && t < KEY[k + 1]) { i = k; break; }
        int a = KEY[i], b = (i == 3) ? KEY[0] + 24000 : KEY[i + 1];
        float f = (t - a) / (float) (b - a);
        seg[0] = i;
        return f * f * (3f - 2f * f);                     // smoothstep
    }

    // indeks palet (pagi=0, siang=1, sore=2, malam=3) untuk urutan kunci (siang, sore, malam, pagi)
    private static final int[] ORDER = {1, 2, 3, 0};

    /** Warna RGB untuk tick tertentu, ditulis ke out (panjang 3). */
    public static void color(int dayTick, float[][] pal, float[] out) {
        int[] seg = new int[1];
        float f = locate(dayTick, seg);
        float[] a = pal[ORDER[seg[0]]], b = pal[ORDER[(seg[0] + 1) % 4]];
        for (int i = 0; i < 3; i++) out[i] = a[i] + (b[i] - a[i]) * f;
    }

    /** Nilai tunggal (misal alpha awan) untuk tick tertentu. */
    public static float value(int dayTick, float[] vals) {
        int[] seg = new int[1];
        float f = locate(dayTick, seg);
        float a = vals[ORDER[seg[0]]], b = vals[ORDER[(seg[0] + 1) % 4]];
        return a + (b - a) * f;
    }
}
