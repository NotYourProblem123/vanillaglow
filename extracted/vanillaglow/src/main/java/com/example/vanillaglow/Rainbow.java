package com.example.vanillaglow;

/** Pelangi muncul setelah hujan reda di siang hari, di sisi berlawanan matahari, lalu memudar. */
public final class Rainbow {
    public float intensity;
    /** -1 = arah -X (barat), +1 = arah +X (timur). Matahari vanilla bergerak di sumbu X. */
    public int dirSign = -1;
    private boolean wet;
    private int hold;

    public void tick(float daylight, float rain, int dayTick) {
        if (rain > 0.35f) wet = true;
        if (rain > 0.12f) {
            hold = 0;                                   // hujan lagi: batal / memudar
        } else if (wet && rain < 0.08f && daylight > 0.5f && hold == 0) {
            wet = false;
            hold = 3000;                                // sekitar 2,5 menit
            dirSign = Math.cos(2 * Math.PI * dayTick / 24000.0) >= 0 ? -1 : 1;
        }
        if (hold > 0) hold--;
        float target = (hold > 0 && daylight > 0.45f && rain < 0.12f) ? Math.min(1f, hold / 400f) : 0f;
        intensity += (target - intensity) * (target > intensity ? 0.005f : 0.015f);
        if (intensity < 0.003f) intensity = 0f;
    }
}
