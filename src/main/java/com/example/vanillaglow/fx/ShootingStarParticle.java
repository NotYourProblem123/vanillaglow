package com.example.vanillaglow.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Bintang jatuh: bergerak melintang layar (kanan/kiri + turun), memudar di ujung. */
public final class ShootingStarParticle extends SkyParticle {
    private final double vx, vy, vz;
    private final int life;
    private final boolean flipped;

    public ShootingStarParticle(ClientLevel level, TextureAtlasSprite sprite, double x, double y, double z,
                                double vx, double vy, double vz, int life, boolean flipped) {
        super(level, x, y, z, sprite);
        this.vx = vx; this.vy = vy; this.vz = vz;
        this.life = life; this.flipped = flipped;
        hardSize(4.5f);
        this.alpha = 0f;
    }

    @Override
    public void tick() {
        if (++age >= life) { remove(); return; }
        moveTo(x + vx, y + vy, z + vz);
        float t = age / (float) life;
        this.alpha = t < 0.15f ? t / 0.15f : 1f - (t - 0.15f) / 0.85f;
    }

    @Override protected float getU0() { return flipped ? super.getU1() : super.getU0(); }
    @Override protected float getU1() { return flipped ? super.getU0() : super.getU1(); }
}
