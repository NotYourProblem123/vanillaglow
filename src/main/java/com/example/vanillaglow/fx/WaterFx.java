package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.WorldSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Efek air. Di bawah air: berkas cahaya tembus dari permukaan, cahaya jaring (caustic) di dasar,
 * partikel plankton. Di atas air: kilau matahari dan busa di pinggir pantai.
 */
public final class WaterFx {
    private WaterFx() {}

    private static final Random RNG = FxUtil.RNG;
    private static final List<AmbientParticle> SHAFTS = new ArrayList<>(), MARINE = new ArrayList<>(),
            CAUSTIC = new ArrayList<>(), GLINT = new ArrayList<>(), FOAM = new ArrayList<>(),
            SPRAY = new ArrayList<>(), CRESTS = new ArrayList<>(), BUBBLES = new ArrayList<>(), SILT = new ArrayList<>();
    private static final List<List<AmbientParticle>> ALL = List.of(SHAFTS, MARINE, CAUSTIC, GLINT, FOAM, SPRAY, CRESTS, BUBBLES, SILT);
    private static int surfaceY = Integer.MIN_VALUE;
    private static Object lastLevel;

    private static int cap(int base, float perf) { return Math.round(base * perf); }

    private static void add(Minecraft mc, List<AmbientParticle> list, AmbientParticle p) {
        list.add(p);
        mc.particleEngine.add(p);
    }

    private static void clear(List<AmbientParticle> list) {
        for (var particle : list) particle.remove();
        list.clear();
    }

    public static void tick(Minecraft mc, WorldSampler.Sample s, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null) return;
        if (lastLevel != level) { for (var l : ALL) l.clear(); surfaceY = Integer.MIN_VALUE; lastLevel = level; }
        for (var l : ALL) l.removeIf(x -> !x.isAlive());
        // Individual modules release their own particles immediately when switched off.
        if (!cfg.oceanPlankton) clear(MARINE);
        if (!cfg.oceanCaustics) clear(CAUSTIC);
        if (!cfg.oceanSunGlitter) clear(GLINT);
        if (!cfg.oceanFoam) clear(FOAM);
        if (!cfg.oceanStormSpray) clear(SPRAY);
        if (!cfg.oceanWaveCrests) clear(CRESTS);
        if (!cfg.oceanBubbles) clear(BUBBLES);
        if (!cfg.oceanDeepSilt) clear(SILT);
        if (!cfg.waterFx || !s.overworld()) {
            // Remove active visuals immediately when the ocean master switch is disabled.
            for (var list : ALL) clear(list);
            return;
        }

        int t = p.tickCount;
        if (p.isUnderWater()) underwater(mc, level, p, s, perf, t);
        else surface(mc, level, p, s, perf, t);
    }

    // ---------------- di bawah air ----------------
    private static void underwater(Minecraft mc, ClientLevel level, LocalPlayer p, WorldSampler.Sample s, float perf, int t) {
        if (t % 20 == 0 || surfaceY == Integer.MIN_VALUE) surfaceY = findSurface(level, p);
        if (surfaceY == Integer.MIN_VALUE) return;
        double depth = surfaceY - p.getEyeY();
        boolean sunny = s.daylight() > 0.3f && s.rain() < 0.8f;
        float intensity = Math.max(0.25f, Math.min(1.5f, VGConfig.get().oceanIntensity));

        // Gelembung kecil naik perlahan; efek visual saja, tidak mengubah buoyancy/fluid.
        if (VGConfig.get().oceanBubbles && BUBBLES.size() < cap(Math.round(18 * intensity), perf) && t % 4 == 0) {
            double[] pos = waterSpot(level, p, 1.5, 8, -4, 3);
            if (pos != null) {
                add(mc, BUBBLES, new AmbientParticle(level, pos[0], pos[1], pos[2],
                        FxUtil.one("water_glint_0"), AmbientParticle.Anim.PULSE, false,
                        0.035f, 0.42f, 55 + RNG.nextInt(45),
                        (RNG.nextDouble() - 0.5) * 0.004, 0.018 + RNG.nextDouble() * 0.012,
                        (RNG.nextDouble() - 0.5) * 0.004, 0.001, 4, 9).tint(0.72f, 0.9f, 1f));
            }
        }

        // Sedimen halus dekat dasar laut, dibatasi agar tidak memenuhi layar.
        if (VGConfig.get().oceanDeepSilt && depth > 3 && SILT.size() < cap(Math.round(12 * intensity), perf) && t % 9 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 2 + RNG.nextDouble() * 6;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            if (floor < p.getY() - 2 && level.getFluidState(new BlockPos(x, floor, z)).is(FluidTags.WATER)) {
                add(mc, SILT, new AmbientParticle(level, x + RNG.nextDouble(), floor + 0.25 + RNG.nextDouble() * 0.8,
                        z + RNG.nextDouble(), FxUtil.one("dust_0"), AmbientParticle.Anim.NONE, false,
                        0.045f, 0.22f, 100 + RNG.nextInt(70),
                        (RNG.nextDouble() - 0.5) * 0.003, 0.002, (RNG.nextDouble() - 0.5) * 0.003,
                        0.001, 5, 12).tint(0.55f, 0.68f, 0.72f));
            }
        }

        // berkas cahaya tembus dari permukaan
        if (sunny && depth < 30 && SHAFTS.size() < cap(Math.round(8 * intensity), perf) && t % 12 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 4 + RNG.nextDouble() * 12;
            float a = 0.14f + 0.12f * s.daylight();
            add(mc, SHAFTS, new AmbientParticle(level, p.getX() + Math.cos(ang) * r, surfaceY - 9, p.getZ() + Math.sin(ang) * r,
                    FxUtil.one("sunbeam"), AmbientParticle.Anim.NONE, false, 9f, a, 200 + RNG.nextInt(120),
                    (RNG.nextDouble() - 0.5) * 0.006, 0, (RNG.nextDouble() - 0.5) * 0.006, 0, 60, 80)
                    .upright().tint(0.6f, 0.9f, 1f).rollInit((RNG.nextFloat() - 0.5f) * 0.24f));
        }

        // plankton melayang
        if (VGConfig.get().oceanPlankton && MARINE.size() < cap(Math.round(30 * intensity), perf) && t % 3 == 0) {
            double[] pos = waterSpot(level, p, 2, 10, -5, 5);
            if (pos != null) {
                add(mc, MARINE, new AmbientParticle(level, pos[0], pos[1], pos[2], FxUtil.frames("dust", 4),
                        AmbientParticle.Anim.CYCLE, false, 0.06f, 0.6f, 120 + RNG.nextInt(80),
                        0, 0, 0, 0.002, 25, 40).tint(0.7f, 0.9f, 1f).drift(0, 0.003, 0));
            }
        }

        // caustic: jaring cahaya di dasar air
        if (VGConfig.get().oceanCaustics && sunny && depth < 20 && CAUSTIC.size() < cap(Math.round(16 * intensity), perf) && t % 5 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 2 + RNG.nextDouble() * 7;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            if (h < surfaceY && level.getFluidState(new BlockPos(x, h, z)).is(FluidTags.WATER)) {
                add(mc, CAUSTIC, new AmbientParticle(level, x + 0.5, h + 0.03, z + 0.5, FxUtil.frames("caustic", 4),
                        AmbientParticle.Anim.CYCLE, true, 1.0f, 0.35f, 70 + RNG.nextInt(40),
                        0, 0, 0, 0, 15, 25).tint(0.8f, 0.95f, 1f).frameEvery(4));
            }
        }
    }

    // ---------------- di atas air ----------------
    private static void surface(Minecraft mc, ClientLevel level, LocalPlayer p, WorldSampler.Sample s, float perf, int t) {
        // kilau matahari di permukaan air
        float intensity = Math.max(0.25f, Math.min(1.5f, VGConfig.get().oceanIntensity));
        boolean daylight = s.daylight() > 0.4f;
        boolean moonlight = s.daylight() < 0.22f && s.rain() < 0.45f;
        if (VGConfig.get().oceanSunGlitter && (daylight || moonlight) && s.rain() < 0.8f && GLINT.size() < cap(Math.round(24 * intensity), perf) && t % 3 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 4 + RNG.nextDouble() * 20;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (isWaterSurface(level, x, z, h)) {
                float glow = daylight ? 1.0f : 0.42f;
                add(mc, GLINT, new AmbientParticle(level, x + RNG.nextDouble(), h - 0.08, z + RNG.nextDouble(),
                        FxUtil.frames("water_glint", 4), AmbientParticle.Anim.PULSE, true, 0.10f, 0.72f * glow,
                        24 + RNG.nextInt(16), 0, 0, 0, 0, 5, 10).tint(0.88f, 0.96f, 1f));
            }
        }

        // Spray badai: semburan kecil terangkat dari permukaan air, terpisah dari busa pantai.
        if (VGConfig.get().oceanStormSpray && s.rain() > 0.45f && SPRAY.size() < cap(Math.round(18 * intensity), perf) && t % 7 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 4 + RNG.nextDouble() * 13;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (isWaterSurface(level, x, z, h)) {
                double vx = (RNG.nextDouble() - 0.5) * 0.035;
                double vz = (RNG.nextDouble() - 0.5) * 0.035;
                add(mc, SPRAY, new AmbientParticle(level, x + RNG.nextDouble(), h - 0.02, z + RNG.nextDouble(),
                        FxUtil.one("foam_" + RNG.nextInt(3)), AmbientParticle.Anim.NONE, false, 0.10f, 0.48f,
                        18 + RNG.nextInt(16), vx, 0.025 + RNG.nextDouble() * 0.025, vz, 0.001, 3, 9)
                        .tint(0.78f, 0.9f, 1f).growTo(0.35f));
            }
        }

        // Kilau puncak gelombang: serpihan pendek di permukaan air, bukan simulasi mesh ombak.
        if (VGConfig.get().oceanWaveCrests && s.rain() < 0.65f && CRESTS.size() < cap(Math.round(12 * intensity), perf) && t % 5 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 3 + RNG.nextDouble() * 15;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (isWaterSurface(level, x, z, h)) {
                add(mc, CRESTS, new AmbientParticle(level, x + 0.2 + RNG.nextDouble() * 0.6, h - 0.06,
                        z + 0.2 + RNG.nextDouble() * 0.6, FxUtil.frames("water_glint", 4),
                        AmbientParticle.Anim.ONCE, true, 0.07f, 0.48f, 12 + RNG.nextInt(10),
                        0, 0, 0, 0, 2, 6).tint(0.8f, 0.93f, 1f));
            }
        }

        // busa di pinggir pantai: kolom air yang bersebelahan dengan blok padat
        if (VGConfig.get().oceanFoam && FOAM.size() < cap(Math.round(18 * intensity), perf) && t % 6 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 4 + RNG.nextDouble() * 12;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * r), z = (int) Math.floor(p.getZ() + Math.sin(ang) * r);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (isWaterSurface(level, x, z, h)) {
                int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : dirs) {
                    BlockPos nb = new BlockPos(x + d[0], h - 1, z + d[1]);
                    if (level.getFluidState(nb).isEmpty() && !level.getBlockState(nb).isAir()) {
                        add(mc, FOAM, new AmbientParticle(level, x + 0.5 + d[0] * 0.38, h - 0.08, z + 0.5 + d[1] * 0.38,
                                FxUtil.one("foam_" + RNG.nextInt(3)), AmbientParticle.Anim.NONE, true, 0.4f, 0.55f,
                                80 + RNG.nextInt(40), 0, 0, 0, 0.001, 20, 40));
                        break;
                    }
                }
            }
        }
    }

    private static boolean isWaterSurface(ClientLevel level, int x, int z, int height) {
        // Heightmap points just above the uppermost motion-blocking block in common water columns.
        return level.getFluidState(new BlockPos(x, height - 1, z)).is(FluidTags.WATER)
                || level.getFluidState(new BlockPos(x, height, z)).is(FluidTags.WATER);
    }

    private static int findSurface(ClientLevel level, LocalPlayer p) {
        int ex = (int) Math.floor(p.getX()), ez = (int) Math.floor(p.getZ()), ey = (int) Math.floor(p.getEyeY());
        for (int dy = 0; dy <= 40; dy++) {
            if (level.getFluidState(new BlockPos(ex, ey + dy, ez)).isEmpty()) return ey + dy;
        }
        return Integer.MIN_VALUE;
    }

    private static double[] waterSpot(ClientLevel level, LocalPlayer p, double rMin, double rMax, double yMin, double yMax) {
        for (int i = 0; i < 6; i++) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = rMin + RNG.nextDouble() * (rMax - rMin);
            double x = p.getX() + Math.cos(ang) * r, y = p.getY() + yMin + RNG.nextDouble() * (yMax - yMin);
            double z = p.getZ() + Math.sin(ang) * r;
            if (!level.getFluidState(BlockPos.containing(x, y, z)).isEmpty()) return new double[]{x, y, z};
        }
        return null;
    }
}
