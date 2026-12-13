package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.WorldSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Spawn partikel suasana di sekitar pemain, dengan batas jumlah (dikali perf dari penjaga FPS). */
public final class AmbientFx {
    private AmbientFx() {}

    private static final List<AmbientParticle> FIREFLY = new ArrayList<>(), DUST = new ArrayList<>(),
            MIST = new ArrayList<>(), RIPPLE = new ArrayList<>();
    private static final Random RNG = new Random();
    private static Object lastLevel;

    private static TextureAtlasSprite[] frames(String prefix, int n) {
        TextureAtlasSprite[] f = new TextureAtlasSprite[n];
        for (int i = 0; i < n; i++) f[i] = Sprites.get(prefix + "_" + i);
        return f;
    }

    public static void tick(Minecraft mc, WorldSampler.Sample s, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null) return;
        if (lastLevel != level) {
            FIREFLY.clear(); DUST.clear(); MIST.clear(); RIPPLE.clear(); lastLevel = level;
        }
        FIREFLY.removeIf(x -> !x.isAlive()); DUST.removeIf(x -> !x.isAlive());
        MIST.removeIf(x -> !x.isAlive());    RIPPLE.removeIf(x -> !x.isAlive());
        if (!s.overworld()) return;

        float night = 1f - s.daylight();
        boolean surface = p.getY() > 55;
        int t = p.tickCount;

        // Kunang-kunang: malam, tidak hujan
        if (cfg.fireflies && surface && night > 0.65f && s.rain() < 0.2f
                && FIREFLY.size() < Math.round(26 * perf) && t % 4 == 0) {
            double[] pos = airSpot(mc, 4, 14, -1, 3);
            if (pos != null) {
                var fp = new AmbientParticle(level, pos[0], pos[1], pos[2], frames("firefly", 6),
                        AmbientParticle.Anim.PULSE, false, 0.2f, 0.95f, 220 + RNG.nextInt(200),
                        0, 0, 0, 0.006, 30, 40);
                FIREFLY.add(fp); mc.particleEngine.add(fp);
            }
        }
        // Debu cahaya: siang cerah
        if (cfg.dust && surface && s.daylight() > 0.7f && s.rain() < 0.1f
                && DUST.size() < Math.round(18 * perf) && t % 6 == 0) {
            double[] pos = airSpot(mc, 3, 12, -0.5, 4);
            if (pos != null) {
                var dp = new AmbientParticle(level, pos[0], pos[1], pos[2], frames("dust", 4),
                        AmbientParticle.Anim.CYCLE, false, 0.09f, 0.55f, 150 + RNG.nextInt(110),
                        0.004, 0.001, 0.003, 0.002, 30, 40);
                DUST.add(dp); mc.particleEngine.add(dp);
            }
        }
        // Kabut tanah: hujan atau pagi hari
        boolean wetMist = s.rain() > 0.3f;
        boolean morningMist = s.morning() > 0.2f && s.rain() < 0.1f;
        if (cfg.mist && surface && (wetMist || morningMist)
                && MIST.size() < Math.round(10 * perf) && t % 10 == 0) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 6 + RNG.nextDouble() * 12;
            double x = p.getX() + Math.cos(ang) * r, z = p.getZ() + Math.sin(ang) * r;
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            if (morningMist || level.isRainingAt(new BlockPos((int) Math.floor(x), h, (int) Math.floor(z)))) {
            var mp = new AmbientParticle(level, x, h + 0.7 + RNG.nextDouble() * 0.5, z,
                    new TextureAtlasSprite[]{ Sprites.get("mist_" + RNG.nextInt(3)) },
                    AmbientParticle.Anim.NONE, false, 2.4f, wetMist ? 0.30f : 0.22f,
                    160 + RNG.nextInt(100), 0.01, 0, 0.004, 0, 40, 60);
            MIST.add(mp); mc.particleEngine.add(mp);
            }
        }
        // Riak hujan di permukaan
        if (cfg.ripples && s.rain() > 0.3f) {
            int n = Math.round(s.rain() * 3f * perf);
            for (int i = 0; i < n && RIPPLE.size() < Math.round(50 * perf); i++) {
                double ang = RNG.nextDouble() * Math.PI * 2, r = 3 + RNG.nextDouble() * 9;
                double x = p.getX() + Math.cos(ang) * r, z = p.getZ() + Math.sin(ang) * r;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
                if (!level.isRainingAt(new BlockPos((int) Math.floor(x), h, (int) Math.floor(z)))) continue;
                var rp = new AmbientParticle(level, x, h + 0.02, z, frames("ripple", 4),
                        AmbientParticle.Anim.ONCE, true, 0.35f, 0.8f, 14, 0, 0, 0, 0, 1, 4);
                RIPPLE.add(rp); mc.particleEngine.add(rp);
            }
        }
    }

    /** Titik acak di udara dekat pemain (blok kosong), atau null kalau gagal. */
    private static double[] airSpot(Minecraft mc, double rMin, double rMax, double yMin, double yMax) {
        var p = mc.player;
        for (int i = 0; i < 6; i++) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = rMin + RNG.nextDouble() * (rMax - rMin);
            double x = p.getX() + Math.cos(ang) * r;
            double y = p.getY() + yMin + RNG.nextDouble() * (yMax - yMin);
            double z = p.getZ() + Math.sin(ang) * r;
            if (mc.level.getBlockState(BlockPos.containing(x, y, z)).isAir()) return new double[]{x, y, z};
        }
        return null;
    }
}
