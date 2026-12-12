package com.example.vanillaglow.fx;

import com.example.vanillaglow.CrowFlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.List;

/** Makhluk terbang visual (gagak/kelelawar/burung): ikut data Crow, ganti frame sayap, flip sesuai arah. */
public final class CrowParticle extends SkyParticle {
    private final CrowFlock.Crow crow;
    private final TextureAtlasSprite[] frames;
    private final List<CrowFlock.Crow> source;
    private boolean flipped;

    public CrowParticle(ClientLevel level, CrowFlock.Crow crow, TextureAtlasSprite[] frames,
                        List<CrowFlock.Crow> source, float half) {
        super(level, crow.x, crow.y, crow.z, frames[0]);
        this.crow = crow; this.frames = frames; this.source = source;
        hardSize(half);
        this.alpha = 0f;
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        if (p == null || !source.contains(crow)) { remove(); return; }
        age++;
        moveTo(crow.x, crow.y, crow.z);
        setSprite(frames[crow.gliding() ? 1 : crow.frame()]);

        double yaw = Math.toRadians(p.getYRot());
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        flipped = (Math.cos(crow.heading) * rx + Math.sin(crow.heading) * rz) < 0;
        this.alpha = Math.min(1f, age / 40f);
    }

    @Override protected float getU0() { return flipped ? super.getU1() : super.getU0(); }
    @Override protected float getU1() { return flipped ? super.getU0() : super.getU1(); }
}
