package com.example.vanillaglow.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Gelombang cincin saat panah/baut dilepas: melaju ke depan sambil membesar dan memudar. */
public final class RingBurstParticle extends SkyParticle {
    private static final int LIFE = 9;
    private final SingleQuadParticle.FacingCameraMode mode;
    private final double dx, dy, dz;
    private final float scale;

    public RingBurstParticle(ClientLevel level, TextureAtlasSprite sprite, double x, double y, double z,
                             double dx, double dy, double dz, float yawRad, float pitchRad, float scale) {
        super(level, x, y, z, sprite);
        this.dx = dx; this.dy = dy; this.dz = dz; this.scale = scale;
        this.mode = (q, cam, pt) -> q.rotationYXZ(-yawRad, pitchRad, 0f);
        this.lifetime = LIFE;
        this.quadSize = 0.25f * scale;
        this.alpha = 0.9f;
    }

    @Override
    public SingleQuadParticle.FacingCameraMode getFacingCameraMode() { return mode; }

    @Override
    public void tick() {
        if (++age >= LIFE) { remove(); return; }
        float t = age / (float) LIFE;
        moveTo(x + dx * 0.35, y + dy * 0.35, z + dz * 0.35);
        this.quadSize = (0.25f + 0.95f * t) * scale;
        this.alpha = 0.9f * (float) Math.pow(1f - t, 1.3);
        this.oRoll = this.roll;
        this.roll += 0.2f;
    }
}
