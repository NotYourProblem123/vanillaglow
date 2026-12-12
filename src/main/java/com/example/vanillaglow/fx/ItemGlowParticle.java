package com.example.vanillaglow.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.item.ItemEntity;

/** Cincin cahaya rebah di tanah di bawah item. Tumbuh kecil -> besar setelah item mendarat. */
public final class ItemGlowParticle extends SkyParticle {
    private static final SingleQuadParticle.FacingCameraMode FLAT =
            (q, cam, pt) -> q.rotationX((float) (-Math.PI / 2));

    final ItemEntity entity;
    final float target, maxAlpha;
    final boolean beamOn;
    final float cr, cg, cb;           // salinan warna (rCol/gCol/bCol itu protected di SingleQuadParticle)
    float grow;                       // 0..1, dibaca juga oleh berkas cahaya
    private int landed;

    public ItemGlowParticle(ClientLevel level, TextureAtlasSprite sprite, ItemEntity e,
                            float r, float g, float b, float target, float maxAlpha, boolean beamOn) {
        super(level, e.getX(), e.getY() + 0.02, e.getZ(), sprite);
        this.entity = e; this.target = target; this.maxAlpha = maxAlpha; this.beamOn = beamOn;
        this.rCol = r; this.gCol = g; this.bCol = b;
        this.cr = r; this.cg = g; this.cb = b;
        this.quadSize = 0.04f;
        this.alpha = 0f;
    }

    @Override
    public SingleQuadParticle.FacingCameraMode getFacingCameraMode() { return FLAT; }

    @Override
    public void tick() {
        boolean gone = entity.isRemoved() || !entity.isAlive();
        if (gone) {
            grow -= 0.15f;
            if (grow <= 0f) { remove(); return; }
        } else {
            age++;
            landed = entity.onGround() ? Math.min(landed + 1, 12) : Math.max(0, landed - 2);
            grow += (Math.min(1f, landed / 10f) - grow) * 0.3f;
            moveTo(entity.getX(), entity.getY() + 0.02, entity.getZ());
        }
        float ease = 1f - (1f - grow) * (1f - grow);
        this.quadSize = 0.04f + (target - 0.04f) * ease * (1f + 0.04f * (float) Math.sin(age * 0.15));
        this.alpha = grow * maxAlpha;
        this.oRoll = this.roll;
        this.roll += 0.03f;
    }
}
