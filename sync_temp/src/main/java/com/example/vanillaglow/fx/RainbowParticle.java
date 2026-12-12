package com.example.vanillaglow.fx;

import com.example.vanillaglow.VanillaGlowClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Satu quad besar berisi busur pelangi (tekstur rainbow_arc 128x128, pusat busur di (64,104)). */
public final class RainbowParticle extends SkyParticle {
    private static final double DIST = 75.0;
    private static final float HALF = 62f;

    public RainbowParticle(ClientLevel level, TextureAtlasSprite sprite) {
        super(level, 0, 0, 0, sprite);
        hardSize(HALF);
        this.alpha = 0f;
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        var r = VanillaGlowClient.RAINBOW;
        if (p == null || r.intensity <= 0f) { remove(); return; }
        age++;
        // pusat busur (horizon) sedikit di bawah kaki pemain; pusat gambar 40/128 di atasnya
        double y = p.getY() - 2 + HALF * 2 * (40.0 / 128.0);
        moveTo(p.getX() + r.dirSign * DIST, y, p.getZ());
        this.alpha = r.intensity * 0.6f;
    }
}
