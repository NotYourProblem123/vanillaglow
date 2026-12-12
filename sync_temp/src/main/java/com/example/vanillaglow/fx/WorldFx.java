package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.WorldSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Efek dunia dan langit: daun jatuh, serbuk sari, kilau salju, abu Nether, cincin kejut petir,
 * berkas sinar matahari, bintang berkelip, halo bulan dan matahari.
 */
public final class WorldFx {
    private WorldFx() {}

    private static final Random RNG = FxUtil.RNG;
    private static final List<AmbientParticle> LEAVES = new ArrayList<>(), POLLEN = new ArrayList<>(),
            SNOW = new ArrayList<>(), ASH = new ArrayList<>(), BEAMS = new ArrayList<>(), STARS = new ArrayList<>();
    private static final List<List<AmbientParticle>> ALL = List.of(LEAVES, POLLEN, SNOW, ASH, BEAMS, STARS);
    private static final Map<LightningBolt, Integer> BOLTS = new IdentityHashMap<>();
    private static final float[][] LEAF_COLORS = {
            {0.45f, 0.75f, 0.25f}, {0.35f, 0.62f, 0.20f}, {0.65f, 0.80f, 0.25f}, {0.90f, 0.60f, 0.20f}};
    private static SkyHaloParticle sunHalo, moonHalo;
    private static Object lastLevel;
    private static int tickNo;
    private static int leafGustCooldown, leafWhirlCooldown;

    private static int cap(int base, float perf) { return Math.round(base * perf); }

    private static void add(Minecraft mc, List<AmbientParticle> list, AmbientParticle p) {
        list.add(p);
        mc.particleEngine.add(p);
    }

    public static void tick(Minecraft mc, WorldSampler.Sample s, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null) return;
        tickNo++;
        if (lastLevel != level) {
            for (var l : ALL) l.clear();
            BOLTS.clear(); sunHalo = null; moonHalo = null; leafGustCooldown = 0; leafWhirlCooldown = 0; lastLevel = level;
        }
        for (var l : ALL) l.removeIf(x -> !x.isAlive());

        int t = p.tickCount;
        boolean surface = p.getY() > 55;
        float night = 1f - s.daylight();

        // ---- Daun jatuh (hutan) ----
        if (cfg.leaves && s.overworld() && s.forest() && surface && s.rain() < 0.5f
                && LEAVES.size() < cap(16, perf) && t % 6 == 0) {
            double[] pos = FxUtil.airSpot(mc, 0, 9, 5, 10);
            if (pos != null) {
                float[] c = LEAF_COLORS[RNG.nextInt(cfg.autumnLeafColors ? LEAF_COLORS.length : 3)];
                add(mc, LEAVES, new AmbientParticle(level, pos[0], pos[1], pos[2], FxUtil.one("leaf_" + RNG.nextInt(2)),
                        AmbientParticle.Anim.NONE, false, 0.1f, 0.95f, 260 + RNG.nextInt(100),
                        0, 0, 0, 0.012, 10, 20)
                        .tint(c[0], c[1], c[2]).drift(0, -0.03, 0).spin((RNG.nextFloat() - 0.5f) * 0.25f));
            }
        }

        // ---- Hembusan angin: hanya partikel daun lokal, tanpa mengubah blok/dunia ----
        if (cfg.leaves && cfg.leafGusts && s.overworld() && s.forest() && surface && s.rain() < 0.65f) {
            if (leafGustCooldown > 0) leafGustCooldown--;
            if (leafGustCooldown == 0 && LEAVES.size() < cap(34, perf) && t % 3 == 0) {
                leafGustCooldown = 55 + RNG.nextInt(90);
                double dx = com.example.vanillaglow.VanillaGlowClient.windX();
                double dz = com.example.vanillaglow.VanillaGlowClient.windZ();
                if (Math.abs(dx) + Math.abs(dz) < 0.01) { dx = 0.7; dz = 0.25; }
                double len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                dx = dx / len * 0.045; dz = dz / len * 0.045;
                for (int i = 0; i < 5 && LEAVES.size() < cap(34, perf); i++) {
                    double[] pos = FxUtil.airSpot(mc, 2, 10, -1, 4);
                    if (pos == null) continue;
                    float[] c = LEAF_COLORS[RNG.nextInt(LEAF_COLORS.length)];
                    add(mc, LEAVES, new AmbientParticle(level, pos[0], pos[1], pos[2],
                            FxUtil.one("leaf_" + RNG.nextInt(2)), AmbientParticle.Anim.NONE, false,
                            0.11f, 0.9f, 100 + RNG.nextInt(80), dx, 0.008, dz, 0.004, 8, 18)
                            .tint(c[0], c[1], c[2]).drift(dx, -0.006, dz)
                            .spin((RNG.nextFloat() - 0.5f) * 0.45f));
                }
            }
        }

        // ---- Pusaran daun dekoratif: animasi partikel saja, tidak memberi gaya ke entity ----
        if (cfg.leaves && cfg.leafWhirlwinds && s.overworld() && s.forest() && surface && s.rain() < 0.45f) {
            if (leafWhirlCooldown > 0) leafWhirlCooldown--;
            if (leafWhirlCooldown == 0 && LEAVES.size() < cap(38, perf) && t % 4 == 0) {
                leafWhirlCooldown = 180 + RNG.nextInt(180);
                double cx = p.getX() + (RNG.nextDouble() - 0.5) * 13;
                double cz = p.getZ() + (RNG.nextDouble() - 0.5) * 13;
                for (int i = 0; i < 9 && LEAVES.size() < cap(38, perf); i++) {
                    double a = i * (Math.PI * 2 / 9.0);
                    double radius = 0.45 + i * 0.10;
                    float[] c = LEAF_COLORS[RNG.nextInt(LEAF_COLORS.length)];
                    add(mc, LEAVES, new AmbientParticle(level, cx + Math.cos(a) * radius,
                            p.getY() + 0.25 + i * 0.16, cz + Math.sin(a) * radius,
                            FxUtil.one("leaf_" + RNG.nextInt(2)), AmbientParticle.Anim.NONE, false,
                            0.10f, 0.85f, 75 + RNG.nextInt(45),
                            -Math.sin(a) * 0.035, 0.018, Math.cos(a) * 0.035, 0.003, 6, 14)
                            .tint(c[0], c[1], c[2]).drift(-Math.sin(a) * 0.035, 0.012, Math.cos(a) * 0.035)
                            .spin(0.28f));
                }
            }
        }

        // ---- Serbuk sari (flower forest) ----
        if (cfg.pollen && s.overworld() && s.flowerForest() && surface && s.daylight() > 0.5f && s.rain() < 0.1f
                && POLLEN.size() < cap(20, perf) && t % 5 == 0) {
            double[] pos = FxUtil.airSpot(mc, 3, 12, -0.5, 3);
            if (pos != null) {
                add(mc, POLLEN, new AmbientParticle(level, pos[0], pos[1], pos[2], FxUtil.frames("dust", 4),
                        AmbientParticle.Anim.CYCLE, false, 0.08f, 0.8f, 160 + RNG.nextInt(100),
                        0, 0, 0, 0.003, 25, 40)
                        .tint(1f, 0.92f, 0.35f).drift(0, 0.004, 0));
            }
        }

        // ---- Kilau salju (biome dingin) ----
        if (cfg.snowSparkle && s.overworld() && s.coldBias() > 0.55f && s.rain() < 0.2f && s.daylight() > 0.3f
                && SNOW.size() < cap(14, perf) && t % 3 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 3 + RNG.nextDouble() * 11;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            var st = level.getBlockState(new BlockPos(x, h - 1, z));
            if (st.is(BlockTags.SNOW) || st.is(BlockTags.ICE)) {
                add(mc, SNOW, new AmbientParticle(level, x + RNG.nextDouble(), h + 0.08, z + RNG.nextDouble(),
                        FxUtil.frames("glint", 4), AmbientParticle.Anim.PULSE, false, 0.05f, 0.95f,
                        16 + RNG.nextInt(8), 0, 0, 0, 0, 2, 6).tint(0.85f, 0.95f, 1f));
            }
        }

        // ---- Abu dan bara Nether ----
        if (cfg.netherAsh && s.nether() && ASH.size() < cap(28, perf) && t % 3 == 0) {
            double[] pos = FxUtil.airSpot(mc, 2, 14, -1, 7);
            if (pos != null) {
                AmbientParticle ap;
                if (RNG.nextInt(8) == 0) {   // bara
                    ap = new AmbientParticle(level, pos[0], pos[1], pos[2], FxUtil.frames("glint", 4),
                            AmbientParticle.Anim.PULSE, false, 0.05f, 0.95f, 40 + RNG.nextInt(30),
                            0, 0, 0, 0.008, 5, 15).tint(1f, 0.55f, 0.22f).drift(0, 0.02, 0);
                } else {                      // abu
                    ap = new AmbientParticle(level, pos[0], pos[1], pos[2], FxUtil.one("ash_" + RNG.nextInt(2)),
                            AmbientParticle.Anim.NONE, false, 0.05f, 0.75f, 140 + RNG.nextInt(80),
                            0, 0, 0, 0.01, 10, 25).drift(0, -0.012, 0).spin((RNG.nextFloat() - 0.5f) * 0.1f);
                }
                add(mc, ASH, ap);
            }
        }

        // ---- Cincin kejut petir (tanpa flash layar) ----
        if (cfg.lightningRing && s.overworld() && s.rain() > 0.3f) {
            for (var b : level.getEntitiesOfClass(LightningBolt.class, p.getBoundingBox().inflate(128))) {
                if (BOLTS.containsKey(b)) continue;
                BOLTS.put(b, tickNo);
                strike(mc, b, perf);
            }
        }
        BOLTS.values().removeIf(v -> tickNo - v > 80);

        // ---- Berkas sinar matahari ----
        if (cfg.godRays && s.overworld() && surface && s.daylight() > 0.55f && s.rain() < 0.2f
                && BEAMS.size() < cap(5, perf) && t % 40 == 0) {
            double sunSign = Math.cos(2 * Math.PI * s.dayTick() / 24000.0) >= 0 ? 1 : -1;   // sisi matahari (sumbu X)
            double ang = (sunSign > 0 ? 0 : Math.PI) + (RNG.nextDouble() - 0.5) * Math.PI * 0.9;
            double r = 14 + RNG.nextDouble() * 14;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            float a = 0.16f + 0.14f * s.sunset();
            add(mc, BEAMS, new AmbientParticle(level, x + 0.5, h + 13, z + 0.5, FxUtil.one("sunbeam"),
                    AmbientParticle.Anim.NONE, false, 14f, a, 360 + RNG.nextInt(240),
                    0, 0, 0, 0, 80, 100)
                    .upright().tint(1f, 0.93f, 0.75f).rollInit((RNG.nextFloat() - 0.5f) * 0.2f));
        }

        // ---- Bintang berkelip ----
        if (cfg.starTwinkle && s.overworld() && night > 0.7f && s.rain() < 0.3f && s.canSeeSky()
                && STARS.size() < cap(14, perf) && t % 5 == 0) {
            double az = RNG.nextDouble() * Math.PI * 2, el = Math.toRadians(8 + RNG.nextDouble() * 77), R = 115;
            add(mc, STARS, new AmbientParticle(level,
                    p.getX() + Math.cos(az) * Math.cos(el) * R, p.getEyeY() + Math.sin(el) * R,
                    p.getZ() + Math.sin(az) * Math.cos(el) * R, FxUtil.frames("glint", 4),
                    AmbientParticle.Anim.PULSE, false, 0.5f, 0.9f, 50 + RNG.nextInt(40), 0, 0, 0, 0, 15, 25)
                    .tint(0.85f, 0.9f, 1f));
        }

        // ---- Halo bulan dan silau matahari ----
        if (cfg.skyHalo && s.overworld()) {
            if (sunHalo == null || !sunHalo.isAlive()) {
                sunHalo = new SkyHaloParticle(level, Sprites.get("sky_halo"), false);
                mc.particleEngine.add(sunHalo);
            }
            if (moonHalo == null || !moonHalo.isAlive()) {
                moonHalo = new SkyHaloParticle(level, Sprites.get("sky_halo"), true);
                mc.particleEngine.add(moonHalo);
            }
        }
    }

    /** Sambaran baru: dua cincin kejut di tanah + percikan menyebar. */
    private static void strike(Minecraft mc, LightningBolt b, float perf) {
        var p = mc.player;
        double d2 = b.distanceToSqr(p);
        if (d2 > 110 * 110) return;
        var level = mc.level;
        double x = b.getX(), y = b.getY() + 0.06, z = b.getZ();

        mc.particleEngine.add(new AmbientParticle(level, x, y, z, FxUtil.one("item_ring"),
                AmbientParticle.Anim.NONE, true, 0.6f, 0.9f, 16, 0, 0, 0, 0, 1, 10)
                .tint(1f, 0.93f, 0.62f).growTo(9f).spin(0.05f));
        mc.particleEngine.add(new AmbientParticle(level, x, y, z, FxUtil.one("item_ring"),
                AmbientParticle.Anim.NONE, true, 0.5f, 0.55f, 26, 0, 0, 0, 0, 2, 16)
                .tint(0.7f, 0.85f, 1f).growTo(16f));

        if (d2 < 64 * 64) {
            int n = Math.max(4, Math.round(14 * perf));
            for (int i = 0; i < n; i++) {
                double ang = RNG.nextDouble() * Math.PI * 2, sp = 0.15 + RNG.nextDouble() * 0.15;
                mc.particleEngine.add(new AmbientParticle(level, x, y + 0.1, z, FxUtil.frames("glint", 4),
                        AmbientParticle.Anim.PULSE, false, 0.07f, 0.95f, 16 + RNG.nextInt(8),
                        Math.cos(ang) * sp, 0.06 + RNG.nextDouble() * 0.1, Math.sin(ang) * sp, 0.01, 1, 8)
                        .tint(1f, 0.95f, 0.7f));
            }
        }
    }
}
