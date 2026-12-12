package com.example.vanillaglow.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Dasar untuk efek langit: tanpa fisika, selalu terang, quad menghadap kamera (tegak). */
public abstract class SkyParticle extends SingleQuadParticle {
    protected SkyParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        this.hasPhysics = false;
        this.gravity = 0f;
        this.lifetime = Integer.MAX_VALUE / 2;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() { return SingleQuadParticle.Layer.TRANSLUCENT; }

    @Override
    public SingleQuadParticle.FacingCameraMode getFacingCameraMode() {
        return SingleQuadParticle.FacingCameraMode.LOOKAT_Y;
    }

    @Override
    protected int getLightCoords(float partialTick) { return 0xF000F0; }

    protected void moveTo(double nx, double ny, double nz) {
        this.xo = this.x; this.yo = this.y; this.zo = this.z;
        this.setPos(nx, ny, nz);
    }

    /** half = setengah sisi quad (blok). Bounding box ikut dibesarkan supaya tidak hilang di tepi layar. */
    protected void hardSize(float half) {
        this.quadSize = half;
        this.setSize(half * 2f, half * 2f);
    }
}
