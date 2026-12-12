package com.example.vanillaglow.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;

/** Halo lembut di sekitar blok cahaya (torch, lantern, glowstone, campfire...). Berkedip untuk api. */
final class LightGlowParticle extends SkyParticle {
    private final BlockPos pos;
    private final LightFx.Kind kind;
    private final float phase;
    private boolean dying;
    private float cur;

    LightGlowParticle(ClientLevel level, TextureAtlasSprite sprite, BlockPos pos, LightFx.Kind kind) {
        super(level, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, sprite);
        this.pos = pos; this.kind = kind;
        this.phase = this.random.nextFloat() * 6.28f;
        this.rCol = kind.r(); this.gCol = kind.g(); this.bCol = kind.b();
        hardSize(kind.size());
        this.alpha = 0f;
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        age++;
        if (!dying) {
            if (p == null || p.distanceToSqr(x, y, z) > 26 * 26) dying = true;
            else if (age % 10 == 0 && LightFx.kind(level.getBlockState(pos)) == null) dying = true;   // blok dihancurkan
        }
        if (dying) {
            cur -= 0.08f;
            if (cur <= 0f) { remove(); return; }
        } else {
            cur = Math.min(1f, cur + 0.06f);
        }
        float flicker = kind.flicker()
                ? 0.82f + 0.18f * (float) Math.sin(age * 0.7 + phase) + 0.08f * (random.nextFloat() - 0.5f)
                : 1f;
        this.alpha = Math.max(0f, kind.alpha() * cur * flicker);
    }
}
