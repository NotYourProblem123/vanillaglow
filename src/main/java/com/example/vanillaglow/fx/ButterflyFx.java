package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.WorldSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Kupu-kupu visual di dekat bunga (forest, plains berbunga, flower forest), siang cerah saja. */
public final class ButterflyFx {
    private ButterflyFx() {}

    private static final String[] COLORS = {"orange", "blue", "yellow", "pink"};
    private static final List<AmbientParticle> LIST = new ArrayList<>();
    private static final Random RNG = new Random();
    private static Object lastLevel;

    public static void tick(Minecraft mc, WorldSampler.Sample s, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null) return;
        if (lastLevel != level) { LIST.clear(); lastLevel = level; }
        LIST.removeIf(x -> !x.isAlive());

        if (!cfg.butterflies || !s.overworld() || s.daylight() < 0.6f || s.rain() > 0.1f) return;
        if (p.tickCount % 20 != 0 || LIST.size() >= Math.round(12 * perf)) return;

        // cari bunga di sekitar pemain (sampel acak, murah)
        for (int i = 0; i < 40; i++) {
            double ang = RNG.nextDouble() * Math.PI * 2, r = 3 + RNG.nextDouble() * 10;
            BlockPos pos = BlockPos.containing(p.getX() + Math.cos(ang) * r,
                    p.getY() + RNG.nextInt(7) - 3, p.getZ() + Math.sin(ang) * r);
            if (!level.getBlockState(pos).is(BlockTags.FLOWERS)) continue;

            String c = COLORS[RNG.nextInt(COLORS.length)];
            TextureAtlasSprite[] f = new TextureAtlasSprite[4];
            for (int k = 0; k < 4; k++) f[k] = Sprites.get("butterfly_" + c + "_" + k);
            double hx = pos.getX() + 0.5, hy = pos.getY() + 1.0, hz = pos.getZ() + 0.5;
            var b = new AmbientParticle(level, hx, hy + 0.3, hz, f, AmbientParticle.Anim.CYCLE, false,
                    0.14f, 1f, 500 + RNG.nextInt(400), 0, 0, 0, 0.03, 20, 40)
                    .home(hx, hy + 0.6, hz, 0.004).flutter(3);
            LIST.add(b);
            mc.particleEngine.add(b);
            break;
        }
    }
}
