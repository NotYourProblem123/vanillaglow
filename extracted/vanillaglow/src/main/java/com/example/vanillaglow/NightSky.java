package com.example.vanillaglow;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Aurora + shooting stars. Pure logic, no Minecraft imports.
 * Render cost: aurora = 3 to 4 translucent quads, shooting star = 1 quad each (max 2).
 */
public final class NightSky {

    // ---------- Aurora ----------
    /** 0..1, glides toward target so it fades in/out slowly. */
    public float auroraIntensity = 0f;
    /** Texture scroll offset (U), advance slowly for a flowing look. */
    public float scrollU = 0f;
    /** Slow sway angle for the curtain, radians. */
    public float sway = 0f;
    /** 0 = green, 1 = more purple/teal. Changes very slowly. */
    public float hueShift = 0f;

    // ---------- Shooting stars ----------
    public static final int MAX_STARS = 2;
    public static final class Star {
        public double dirX, dirY, dirZ;   // unit direction to the star's current sky point
        public double velX, velY, velZ;   // sky-point velocity (per tick), mostly downward
        public int age, life;
        /** 0..1 fade: quick in, long out. */
        public float alpha() {
            float t = age / (float) life;
            return t < 0.15f ? t / 0.15f : 1f - (t - 0.15f) / 0.85f;
        }
    }
    private final List<Star> stars = new ArrayList<>();
    private final Random rng = new Random();
    /** Jumlah bintang jatuh yang belum dibuatkan partikel (dibaca & dikurangi oleh SkyFx). */
    public int pendingStars = 0;
    private int cooldown = 600; // ticks until next possible star

    public List<Star> stars() { return stars; }

    /**
     * @param night      0..1 (1 = full night). Use 1 - daylight.
     * @param rain       0..1
     * @param canSeeSky  false in caves/indoors -> everything fades and work stops
     * @param coldBias   0..1 (snowy/taiga biomes = stronger aurora). 0 still allows a faint one.
     */
    public void tick(float night, float rain, boolean canSeeSky, float coldBias) {
        boolean ok = canSeeSky && night > 0.6f && rain < 0.2f;

        // aurora: glide toward target
        float target = ok ? 0.35f + 0.65f * coldBias : 0f;
        auroraIntensity += (target - auroraIntensity) * 0.01f;
        if (auroraIntensity < 0.01f && target == 0f) auroraIntensity = 0f;
        if (auroraIntensity > 0f) {
            scrollU += 0.0006f;
            sway += 0.004f;
            hueShift = 0.5f + 0.5f * (float) Math.sin(sway * 0.15);
        }

        // shooting stars: rare, never when it isn't night
        if (!ok) { stars.clear(); return; }
        if (--cooldown <= 0 && stars.size() < MAX_STARS) {
            spawnStar();
            cooldown = 600 + rng.nextInt(1800); // 30 to 120 s
        }
        for (var it = stars.iterator(); it.hasNext();) {
            Star s = it.next();
            s.age++;
            s.dirX += s.velX; s.dirY += s.velY; s.dirZ += s.velZ;
            double len = Math.sqrt(s.dirX*s.dirX + s.dirY*s.dirY + s.dirZ*s.dirZ);
            s.dirX /= len; s.dirY /= len; s.dirZ /= len;
            if (s.age >= s.life || s.dirY < 0.05) it.remove();
        }
    }

    private void spawnStar() {
        Star s = new Star();
        double yaw = rng.nextDouble() * Math.PI * 2;
        double elev = Math.toRadians(35 + rng.nextDouble() * 40); // start fairly high
        s.dirX = Math.cos(yaw) * Math.cos(elev);
        s.dirY = Math.sin(elev);
        s.dirZ = Math.sin(yaw) * Math.cos(elev);
        double travel = yaw + (rng.nextBoolean() ? 0.6 : -0.6);   // diagonal sweep
        double sp = 0.035 + rng.nextDouble() * 0.02;
        s.velX = Math.cos(travel) * sp;
        s.velZ = Math.sin(travel) * sp;
        s.velY = -sp * 0.9;
        s.life = 14 + rng.nextInt(10); // ~0.7 to 1.2 s
        stars.add(s);
        pendingStars++;
    }
}
