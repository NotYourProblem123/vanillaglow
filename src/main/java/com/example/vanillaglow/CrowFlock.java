package com.example.vanillaglow;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Visual-only crows. Pure logic (no Minecraft imports) so it survives API changes.
 * Cost: a few dozen float ops per crow per tick. No entity, no AI, no collision.
 */
public final class CrowFlock {
    public static final int MAX_CROWS = 5;          // hard cap
    public static final double MIN_ALT = 35, MAX_ALT = 60; // blocks above player
    public static final double DESPAWN_DIST = 110;

    public static final class Crow {
        public double x, y, z, heading, speed, baseAlt, phase, turn;
        public double flapRate = 0.35;
        public int age;
        /** 0..3 -> crow_0..crow_3 (flap cycle). Slow flap + occasional glide. */
        public int frame() {
            double f = (age * flapRate + phase) % 4.0;
            return (int) f;
        }
        public boolean gliding() { return Math.sin(age * 0.02 + phase) > 0.75; }
    }

    private final List<Crow> crows = new ArrayList<>();
    private final Random rng = new Random();

    public List<Crow> crows() { return crows; }

    /**
     * @param px,py,pz player position
     * @param daylight 0..1 (crows only fly in daylight / dusk)
     * @param rain     0..1 (no crows in storms)
     * @param canSeeSky false in caves/indoors -> skip all work
     */
    public void tick(double px, double py, double pz, float daylight, float rain, boolean canSeeSky) {
        if (!canSeeSky || daylight < 0.25f || rain > 0.3f) { fadeOut(); return; }

        // rare spawn, one at a time, a bit upwind of the player
        if (crows.size() < MAX_CROWS && rng.nextInt(400) == 0) spawn(px, py, pz);

        for (var it = crows.iterator(); it.hasNext();) {
            Crow c = it.next();
            c.age++;
            // lazy wandering: heading drifts, speed varies slightly
            c.turn += (rng.nextDouble() - 0.5) * 0.004;
            c.turn *= 0.98;
            c.heading += c.turn;
            double v = c.gliding() ? c.speed * 0.8 : c.speed;
            c.x += Math.cos(c.heading) * v;
            c.z += Math.sin(c.heading) * v;
            c.y = py + c.baseAlt + Math.sin(c.age * 0.03 + c.phase) * 1.5; // gentle bob

            double dx = c.x - px, dz = c.z - pz;
            if (dx * dx + dz * dz > DESPAWN_DIST * DESPAWN_DIST) it.remove();
        }
    }

    private void spawn(double px, double py, double pz) {
        Crow c = new Crow();
        double ang = rng.nextDouble() * Math.PI * 2, r = 70 + rng.nextDouble() * 20;
        c.x = px + Math.cos(ang) * r;
        c.z = pz + Math.sin(ang) * r;
        c.baseAlt = MIN_ALT + rng.nextDouble() * (MAX_ALT - MIN_ALT);
        c.y = py + c.baseAlt;
        c.heading = ang + Math.PI + (rng.nextDouble() - 0.5);  // fly across the sky
        c.speed = 0.25 + rng.nextDouble() * 0.15;               // blocks per tick
        c.phase = rng.nextDouble() * 4;
        crows.add(c);
    }

    private void fadeOut() {
        // simple: remove one crow every few ticks so they don't vanish all at once
        if (!crows.isEmpty() && rng.nextInt(20) == 0) crows.remove(crows.size() - 1);
    }
}
