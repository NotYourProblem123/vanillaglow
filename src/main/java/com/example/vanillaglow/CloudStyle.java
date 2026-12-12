package com.example.vanillaglow;

/**
 * Story-mode-like cloud coloring: soft pastel top, cool blue-gray underside,
 * warm pink/orange at sunrise/sunset, dark and desaturated in rain.
 * Pure logic. Output = 3 RGB colors (0..1) for top / side / bottom faces.
 */
public final class CloudStyle {
    public final float[] top = {1f, 0.98f, 0.94f};
    public final float[] side = {0.88f, 0.92f, 0.98f};
    public final float[] bottom = {0.74f, 0.80f, 0.91f};

    // Cloud geometry suggestions (blocks). Fewer, puffier, a bit lower than vanilla.
    public static final float HEIGHT_OFFSET = -6f;   // vs vanilla cloud height
    public static final float THICKNESS = 2.5f;      // vanilla 4: lebih tipis = kesan lapisan awan gepeng
    public static final float SPEED_MULT = 0.7f;     // slower drift = calmer
    /** Transparansi awan 0..1: agak tembus saat sunset/senja seperti referensi. */
    public float alpha = 0.95f;
    /** Kilat di dalam awan 0..1 (hanya awan yang menyala, tidak ada flash layar). */
    public float flash;
    private final java.util.Random rng = new java.util.Random();

    public void tickFlash(float storm) {
        flash *= 0.86f;
        if (storm > 0.5f) {
            if (flash < 0.05f && rng.nextInt(90) == 0) flash = 1f;                    // sambaran baru
            else if (flash > 0.1f && flash < 0.45f && rng.nextInt(12) == 0) flash = 0.8f; // kedip kedua
        }
        if (flash < 0.01f) flash = 0f;
    }

    private static final float[] DAY_TOP = {0.88f, 0.92f, 0.98f}, DAY_SIDE = {0.80f, 0.86f, 0.96f}, DAY_BOT = {0.72f, 0.79f, 0.93f};
    private static final float[] SUN_TOP = {1.00f, 0.87f, 0.85f}, SUN_SIDE = {0.93f, 0.76f, 0.84f}, SUN_BOT = {0.70f, 0.62f, 0.86f};
    private static final float[] NIGHT_TOP = {0.36f, 0.38f, 0.62f}, NIGHT_SIDE = {0.28f, 0.30f, 0.52f}, NIGHT_BOT = {0.20f, 0.22f, 0.42f};
    private static final float[] RAIN_TOP = {0.66f, 0.69f, 0.74f}, RAIN_SIDE = {0.52f, 0.55f, 0.62f}, RAIN_BOT = {0.40f, 0.43f, 0.50f};

    /**
     * @param daylight 0..1
     * @param sunset   0..1 (peaks at sunrise/sunset, 0 at midday and midnight)
     * @param rain     0..1
     */
    public void update(float daylight, float sunset, float rain) {
        mix(top,    DAY_TOP,  SUN_TOP,  NIGHT_TOP,  RAIN_TOP,  daylight, sunset, rain);
        mix(side,   DAY_SIDE, SUN_SIDE, NIGHT_SIDE, RAIN_SIDE, daylight, sunset, rain);
        mix(bottom, DAY_BOT,  SUN_BOT,  NIGHT_BOT,  RAIN_BOT,  daylight, sunset, rain);
        alpha = 0.95f - 0.17f * sunset - 0.10f * (1f - daylight);
    }

    private final float[] tmp = new float[3];

    /**
     * Warna awan buatan sendiri (config) per waktu hari. Dipanggil setelah update() supaya menimpa palet bawaan.
     * Sisi dan bawah awan diturunkan dari warna atas; hujan menggeser ke abu-abu seperti biasa.
     */
    public void applyPalette(int dayTick, float rain) {
        com.example.vanillaglow.sky.SkyPalette.color(dayTick, com.example.vanillaglow.sky.SkyPalette.CLOUD, tmp);
        for (int i = 0; i < 3; i++) {
            float topC = tmp[i] + (RAIN_TOP[i] - tmp[i]) * rain;
            top[i] = topC;
            side[i] = topC * (i == 2 ? 0.97f : 0.90f);
            bottom[i] = topC * (i == 2 ? 0.90f : 0.78f);
        }
        float fade = com.example.vanillaglow.sky.SkyPalette.value(dayTick, com.example.vanillaglow.sky.SkyPalette.CLOUD_FADE);
        alpha = 0.95f * Math.max(0f, Math.min(1f, fade));
    }

    /**
     * Campur warna awan vanilla (ARGB, sudah ikut waktu/cuaca) dengan palet kita.
     * 65% palet kita, 35% vanilla, supaya perubahan terang/gelap vanilla tetap kebawa.
     * Alpha vanilla dikali alpha kita; kalau vanilla alpha 0 tetap 0.
     */
    public int tint(int vanillaArgb) {
        final float k = 0.65f;
        int va = vanillaArgb >>> 24, vr = (vanillaArgb >> 16) & 255, vg = (vanillaArgb >> 8) & 255, vb = vanillaArgb & 255;
        int r = clamp255(vr + (top[0] * 255f - vr) * k);
        int g = clamp255(vg + (top[1] * 255f - vg) * k);
        int b = clamp255(vb + (top[2] * 255f - vb) * k);
        int a = clamp255(va * alpha);
        if (flash > 0f) {
            r = clamp255(r + (235 - r) * flash * 0.75f);
            g = clamp255(g + (240 - g) * flash * 0.75f);
            b = clamp255(b + (255 - b) * flash * 0.75f);
            a = clamp255(a + flash * 60f);
        }
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int clamp255(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    private static void mix(float[] out, float[] day, float[] sun, float[] night, float[] rainC,
                            float daylight, float sunset, float rain) {
        for (int i = 0; i < 3; i++) {
            float c = night[i] + (day[i] - night[i]) * daylight;   // night <-> day
            c += (sun[i] - c) * sunset;                            // sunset tint
            c += (rainC[i] - c) * rain;                            // storm gray
            out[i] = c;
        }
    }
}
