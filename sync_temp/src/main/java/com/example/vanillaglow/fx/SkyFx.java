package com.example.vanillaglow.fx;

import com.example.vanillaglow.CrowFlock;
import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.VanillaGlowClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Mengelola efek langit: aurora, pelangi, bintang jatuh, dan makhluk terbang. */
public final class SkyFx {
    private SkyFx() {}

    private static final List<AuroraParticle> AURORA = new ArrayList<>();
    private static final List<RainbowParticle> RAINBOW = new ArrayList<>();
    private static final Map<CrowFlock.Crow, CrowParticle> CROWS = new IdentityHashMap<>(),
            BATS = new IdentityHashMap<>(), BIRDS = new IdentityHashMap<>();
    private static final Random RNG = new Random();
    private static Object lastLevel;

    public static void tick(Minecraft mc, VGConfig cfg) {
        var level = mc.level;
        var player = mc.player;
        if (level == null || player == null) return;
        if (lastLevel != level) {
            AURORA.clear(); RAINBOW.clear(); CROWS.clear(); BATS.clear(); BIRDS.clear(); lastLevel = level;
        }
        var sky = VanillaGlowClient.NIGHT_SKY;

        // Aurora
        AURORA.removeIf(p -> !p.isAlive());
        boolean pipe = com.example.vanillaglow.sky.SkyLayer.active(cfg);
        if (cfg.aurora && !pipe && AURORA.isEmpty() && sky.auroraIntensity > 0.03f) {
            TextureAtlasSprite s = Sprites.get("aurora_tile");
            for (int i = 0; i < AuroraParticle.COUNT; i++) {
                var p = new AuroraParticle(level, s, i);
                AURORA.add(p); mc.particleEngine.add(p);
            }
        }
        // Pelangi
        RAINBOW.removeIf(p -> !p.isAlive());
        if (cfg.rainbow && !pipe && RAINBOW.isEmpty() && VanillaGlowClient.RAINBOW.intensity > 0.03f) {
            var p = new RainbowParticle(level, Sprites.get("rainbow_arc"));
            RAINBOW.add(p); mc.particleEngine.add(p);
        }
        // Makhluk terbang
        sync(mc, level, VanillaGlowClient.CROWS.crows(), CROWS, "crow", 1.2f);
        sync(mc, level, VanillaGlowClient.BATS.list(), BATS, "bat", 0.7f);
        sync(mc, level, VanillaGlowClient.BIRDS.list(), BIRDS, "bird", 0.55f);

        // Bintang jatuh
        while (sky.pendingStars > 0) {
            sky.pendingStars--;
            if (cfg.shootingStars) spawnStar(mc);
        }
    }

    private static void sync(Minecraft mc, ClientLevel level, List<CrowFlock.Crow> source,
                             Map<CrowFlock.Crow, CrowParticle> map, String prefix, float half) {
        map.values().removeIf(p -> !p.isAlive());
        for (CrowFlock.Crow c : source) {
            if (map.containsKey(c)) continue;
            TextureAtlasSprite[] f = new TextureAtlasSprite[4];
            for (int i = 0; i < 4; i++) f[i] = Sprites.get(prefix + "_" + i);
            var p = new CrowParticle(level, c, f, source, half);
            map.put(c, p); mc.particleEngine.add(p);
        }
    }

    private static void spawnStar(Minecraft mc) {
        var p = mc.player;
        double azim = Math.toRadians(p.getYRot()) + Math.toRadians(-50 + RNG.nextDouble() * 100);
        double elev = Math.toRadians(30 + RNG.nextDouble() * 30);
        double R = 110;
        double fx = -Math.sin(azim), fz = Math.cos(azim);
        double x = p.getX() + fx * Math.cos(elev) * R;
        double y = p.getEyeY() + Math.sin(elev) * R;
        double z = p.getZ() + fz * Math.cos(elev) * R;

        boolean left = RNG.nextBoolean();
        double dir = left ? -1 : 1;
        double rx = -Math.cos(azim) * dir, rz = -Math.sin(azim) * dir;
        double speed = 3.2;
        mc.particleEngine.add(new ShootingStarParticle(mc.level, Sprites.get("star_streak"),
                x, y, z, rx * speed, -speed * 0.45, rz * speed, 16 + RNG.nextInt(8), left));
    }
}
