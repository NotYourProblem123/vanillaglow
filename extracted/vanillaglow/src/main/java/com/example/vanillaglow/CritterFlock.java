package com.example.vanillaglow;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Makhluk terbang visual (kelelawar, burung kecil). Logika murni, memakai CrowFlock.Crow sebagai data. */
public final class CritterFlock {
    private final List<CrowFlock.Crow> list = new ArrayList<>();
    private final Random rng = new Random();
    private final int max, spawnOdds;
    private final double minAlt, maxAlt, speedMin, speedMax, turnNoise, flap;

    public CritterFlock(int max, double minAlt, double maxAlt, double speedMin, double speedMax,
                        double turnNoise, double flap, int spawnOdds) {
        this.max = max; this.minAlt = minAlt; this.maxAlt = maxAlt;
        this.speedMin = speedMin; this.speedMax = speedMax;
        this.turnNoise = turnNoise; this.flap = flap; this.spawnOdds = spawnOdds;
    }

    public List<CrowFlock.Crow> list() { return list; }

    public void tick(double px, double py, double pz, boolean active, float perf) {
        int cap = Math.max(0, Math.round(max * perf));
        if (!active || list.size() > cap) {
            if (!list.isEmpty() && rng.nextInt(20) == 0) list.remove(list.size() - 1);
            if (!active) return;
        }
        if (list.size() < cap && rng.nextInt(spawnOdds) == 0) spawn(px, py, pz);

        for (var it = list.iterator(); it.hasNext();) {
            CrowFlock.Crow c = it.next();
            c.age++;
            c.turn += (rng.nextDouble() - 0.5) * turnNoise;
            c.turn *= 0.95;
            c.heading += c.turn;
            c.x += Math.cos(c.heading) * c.speed;
            c.z += Math.sin(c.heading) * c.speed;
            c.y = py + c.baseAlt + Math.sin(c.age * 0.07 + c.phase) * 1.2;
            double dx = c.x - px, dz = c.z - pz;
            if (dx * dx + dz * dz > 85 * 85) it.remove();
        }
    }

    private void spawn(double px, double py, double pz) {
        CrowFlock.Crow c = new CrowFlock.Crow();
        double ang = rng.nextDouble() * Math.PI * 2, r = 40 + rng.nextDouble() * 20;
        c.x = px + Math.cos(ang) * r;
        c.z = pz + Math.sin(ang) * r;
        c.baseAlt = minAlt + rng.nextDouble() * (maxAlt - minAlt);
        c.y = py + c.baseAlt;
        c.heading = ang + Math.PI + (rng.nextDouble() - 0.5);
        c.speed = speedMin + rng.nextDouble() * (speedMax - speedMin);
        c.phase = rng.nextDouble() * 4;
        c.flapRate = flap;
        list.add(c);
    }
}
