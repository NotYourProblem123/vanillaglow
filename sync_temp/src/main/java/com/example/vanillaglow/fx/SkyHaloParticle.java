package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Halo lembut di sekitar bulan (malam) dan silau di sekitar matahari (siang, makin hangat saat sunset). */
public final class SkyHaloParticle extends SkyParticle {
    private final boolean moon;

    public SkyHaloParticle(ClientLevel level, TextureAtlasSprite sprite, boolean moon) {
        super(level, 0, 0, 0, sprite);
        this.moon = moon;
        hardSize(moon ? 20f : 27f);
        this.alpha = 0f;
        if (moon) { rCol = 0.75f; gCol = 0.85f; bCol = 1f; } else { rCol = 1f; gCol = 0.9f; bCol = 0.6f; }
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        if (p == null || !VGConfig.get().skyHalo) { remove(); return; }
        age++;
        // Matahari vanilla bergerak di bidang X-Y: terbit di +X (timur), terbenam di -X (barat)
        long t = Math.floorMod(level.getDefaultClockTime(), 24000L);
        double th = 2 * Math.PI * t / 24000.0, c = Math.cos(th), sn = Math.sin(th);
        double elev = moon ? -sn : sn, dx = moon ? -c : c;
        if (elev <= 0.02) { alpha = 0f; return; }          // di bawah horizon

        double R = 110;
        moveTo(p.getX() + dx * R, p.getEyeY() + elev * R, p.getZ());
        float rain = level.getRainLevel(1f);
        float fade = (float) Math.min(1.0, elev * 3.0) * (1f - 0.8f * rain);
        if (moon) {
            alpha = 0.28f * fade;
        } else {
            float sunset = (float) Math.max(0.0, 1.0 - Math.abs(sn) / 0.3);
            alpha = (0.18f + 0.2f * sunset) * fade;
            gCol = 0.9f - 0.25f * sunset;
            bCol = 0.6f - 0.3f * sunset;
        }
    }
}
