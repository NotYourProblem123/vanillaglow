package com.example.vanillaglow.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;

import java.util.Random;

/** Fungsi bantu bersama untuk efek dunia, cahaya, dan air. */
final class FxUtil {
    private FxUtil() {}

    static final Random RNG = new Random();

    static TextureAtlasSprite[] frames(String prefix, int n) {
        TextureAtlasSprite[] f = new TextureAtlasSprite[n];
        for (int i = 0; i < n; i++) f[i] = Sprites.get(prefix + "_" + i);
        return f;
    }

    static TextureAtlasSprite[] one(String name) {
        return new TextureAtlasSprite[]{ Sprites.get(name) };
    }

    /** Titik acak di udara dekat pemain (blok kosong), atau null kalau gagal. */
    static double[] airSpot(Minecraft mc, double rMin, double rMax, double yMin, double yMax) {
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
