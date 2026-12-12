package com.example.vanillaglow.fx;

import com.example.vanillaglow.VanillaGlowClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Satu potong tirai aurora. COUNT potong berjajar membentuk busur di langit, tetap di dunia (arah utara). */
public final class AuroraParticle extends SkyParticle {
    public static final int COUNT = 7;
    private static final double RADIUS = 100.0, ARC = Math.toRadians(150), CENTER = Math.toRadians(-90);
    private static final float HALF = 21f;
    private final int index;

    public AuroraParticle(ClientLevel level, TextureAtlasSprite sprite, int index) {
        super(level, 0, 0, 0, sprite);
        this.index = index;
        hardSize(HALF);
        this.alpha = 0f;
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        var sky = VanillaGlowClient.NIGHT_SKY;
        if (p == null || sky.auroraIntensity <= 0.005f) { remove(); return; }
        age++;

        double t = COUNT > 1 ? index / (double) (COUNT - 1) : 0.5;
        double ang = CENTER + (t - 0.5) * ARC + Math.sin(age * 0.004 + index) * 0.03;
        double y = p.getY() + 55 + Math.sin(age * 0.02 + index * 0.7) * 2.0;
        moveTo(p.getX() + Math.cos(ang) * RADIUS, y, p.getZ() + Math.sin(ang) * RADIUS);

        float edge = 1f - (float) Math.pow(Math.abs(2 * t - 1), 2) * 0.7f;           // ujung busur lebih redup
        float pulse = 0.8f + 0.2f * (float) Math.sin(age * 0.03 + index * 1.3);
        this.alpha = Math.min(0.85f, sky.auroraIntensity) * edge * pulse;
        this.rCol = 1f; this.gCol = 1f - 0.12f * sky.hueShift; this.bCol = 1f;
    }
}
