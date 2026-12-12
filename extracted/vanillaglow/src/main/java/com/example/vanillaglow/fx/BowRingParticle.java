package com.example.vanillaglow.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Cincin di depan busur/crossbow. Ukurannya kecil -> besar mengikuti charge (BowFx.S.prog).
 * Crossbow yang sudah terisi: cincin diam sedang (penanda "loaded").
 */
public final class BowRingParticle extends SkyParticle {
    // Quad menghadap arah bidik pemain (bukan menghadap kamera)
    private static final SingleQuadParticle.FacingCameraMode AIM = (q, cam, pt) -> {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        q.rotationYXZ((float) -Math.toRadians(p.getViewYRot(pt)), (float) Math.toRadians(p.getViewXRot(pt)), 0f);
    };

    public BowRingParticle(ClientLevel level, TextureAtlasSprite sprite) {
        super(level, 0, 0, 0, sprite);
        this.quadSize = 0.06f;
        this.alpha = 0f;
    }

    @Override
    public SingleQuadParticle.FacingCameraMode getFacingCameraMode() { return AIM; }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        var s = BowFx.S;
        if (p == null || !s.active) {                     // dilepas / dibatalkan: pudar cepat
            alpha -= 0.25f;
            if (alpha <= 0f) remove();
            return;
        }
        age++;
        double[] a = BowFx.anchor(p);
        moveTo(a[0], a[1], a[2]);

        float prog = s.prog;
        if (s.idle) {                                      // crossbow terisi: cincin sedang, redup, pelan
            this.quadSize = 0.30f;
            this.alpha = 0.35f + 0.08f * (float) Math.sin(age * 0.15);
            this.oRoll = this.roll; this.roll += 0.04f;
            return;
        }
        // kecil -> besar mengikuti charge
        this.quadSize = 0.06f + 0.44f * prog;
        float pulse = prog >= 1f ? 0.1f * (float) Math.sin(age * 0.5) : 0f;
        this.alpha = Math.min(1f, age / 3f) * (0.45f + 0.4f * prog + pulse);
        this.oRoll = this.roll;
        this.roll += 0.08f + 0.17f * prog;                 // makin penuh makin cepat berputar
    }
}
