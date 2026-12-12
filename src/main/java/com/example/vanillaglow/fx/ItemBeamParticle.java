package com.example.vanillaglow.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Berkas cahaya tipis tegak dari cincin ke atas (hanya untuk rarity uncommon ke atas). */
public final class ItemBeamParticle extends SkyParticle {
    private final ItemGlowParticle ring;

    public ItemBeamParticle(ClientLevel level, TextureAtlasSprite sprite, ItemGlowParticle ring) {
        super(level, ring.entity.getX(), ring.entity.getY() + 0.62, ring.entity.getZ(), sprite);
        this.ring = ring;
        hardSize(0.6f);                                   // sisi 1.2 blok, berkas ~0.15 lebar
        this.rCol = ring.cr; this.gCol = ring.cg; this.bCol = ring.cb;
        this.alpha = 0f;
    }

    @Override
    public void tick() {
        if (!ring.isAlive()) { remove(); return; }
        age++;
        var e = ring.entity;
        moveTo(e.getX(), e.getY() + 0.62, e.getZ());
        this.alpha = ring.grow * 0.55f * (0.85f + 0.15f * (float) Math.sin(age * 0.2));
    }
}
