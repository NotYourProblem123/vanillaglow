package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Glow lembut di sekitar sumber cahaya + bara kecil yang naik dari api. Mencari blok lewat sampel acak. */
public final class LightFx {
    private LightFx() {}

    record Kind(float r, float g, float b, float size, float alpha, boolean flicker, int emberOdds) {}

    private static final Kind TORCH = new Kind(1.00f, 0.72f, 0.35f, 0.75f, 0.40f, true, 28);
    private static final Kind SOUL = new Kind(0.40f, 0.85f, 1.00f, 0.75f, 0.40f, true, 40);
    private static final Kind LANTERN = new Kind(1.00f, 0.78f, 0.40f, 0.95f, 0.38f, false, 0);
    private static final Kind SOUL_LANTERN = new Kind(0.45f, 0.85f, 1.00f, 0.95f, 0.38f, false, 0);
    private static final Kind GLOWSTONE = new Kind(1.00f, 0.88f, 0.55f, 1.25f, 0.30f, false, 0);
    private static final Kind SHROOM = new Kind(1.00f, 0.62f, 0.30f, 1.20f, 0.30f, false, 0);
    private static final Kind SEA = new Kind(0.70f, 1.00f, 0.95f, 1.20f, 0.28f, false, 0);
    private static final Kind END_ROD = new Kind(1.00f, 1.00f, 1.00f, 0.70f, 0.35f, false, 0);
    private static final Kind CAMPFIRE = new Kind(1.00f, 0.65f, 0.30f, 1.20f, 0.42f, true, 6);
    private static final Kind SOUL_CAMP = new Kind(0.40f, 0.85f, 1.00f, 1.20f, 0.42f, true, 8);

    static Kind kind(BlockState st) {
        if (st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH)) return TORCH;
        if (st.is(Blocks.SOUL_TORCH) || st.is(Blocks.SOUL_WALL_TORCH)) return SOUL;
        if (st.is(Blocks.LANTERN) || st.is(Blocks.JACK_O_LANTERN)) return LANTERN;
        if (st.is(Blocks.SOUL_LANTERN)) return SOUL_LANTERN;
        if (st.is(Blocks.GLOWSTONE)) return GLOWSTONE;
        if (st.is(Blocks.SHROOMLIGHT)) return SHROOM;
        if (st.is(Blocks.SEA_LANTERN)) return SEA;
        if (st.is(Blocks.END_ROD)) return END_ROD;
        if (st.is(Blocks.CAMPFIRE) && st.getValue(BlockStateProperties.LIT)) return CAMPFIRE;
        if (st.is(Blocks.SOUL_CAMPFIRE) && st.getValue(BlockStateProperties.LIT)) return SOUL_CAMP;
        return null;
    }

    private static final Map<BlockPos, LightGlowParticle> GLOWS = new HashMap<>();
    private static final Map<BlockPos, Kind> KINDS = new HashMap<>();
    private static final List<AmbientParticle> EMBERS = new ArrayList<>();
    private static final Random RNG = FxUtil.RNG;
    private static Object lastLevel;

    public static void tick(Minecraft mc, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null || !cfg.lightGlow) { GLOWS.values().forEach(g -> g.remove()); GLOWS.clear(); KINDS.clear(); return; }
        if (lastLevel != level) { GLOWS.clear(); KINDS.clear(); EMBERS.clear(); lastLevel = level; }

        GLOWS.entrySet().removeIf(e -> {
            boolean dead = !e.getValue().isAlive();
            if (dead) KINDS.remove(e.getKey());
            return dead;
        });
        EMBERS.removeIf(x -> !x.isAlive());

        // cari sumber cahaya baru: 60 sampel acak tiap 10 tick
        int cap = Math.max(4, Math.round(20 * perf));
        if (p.tickCount % 10 == 0 && GLOWS.size() < cap) {
            int found = 0;
            for (int i = 0; i < 60 && found < 2; i++) {
                BlockPos pos = BlockPos.containing(p.getX() + (RNG.nextDouble() - 0.5) * 28,
                        p.getY() + RNG.nextInt(12) - 5, p.getZ() + (RNG.nextDouble() - 0.5) * 28);
                if (GLOWS.containsKey(pos)) continue;
                Kind k = kind(level.getBlockState(pos));
                if (k == null) continue;
                var g = new LightGlowParticle(level, Sprites.get("light_halo"), pos, k);
                GLOWS.put(pos, g);
                KINDS.put(pos, k);
                mc.particleEngine.add(g);
                found++;
            }
        }

        // bara naik dari api
        int emberCap = Math.round(20 * perf);
        for (var en : KINDS.entrySet()) {
            Kind k = en.getValue();
            if (k.emberOdds() <= 0 || EMBERS.size() >= emberCap || RNG.nextInt(k.emberOdds()) != 0) continue;
            BlockPos pos = en.getKey();
            var ember = new AmbientParticle(level, pos.getX() + 0.5 + (RNG.nextDouble() - 0.5) * 0.2,
                    pos.getY() + 0.8, pos.getZ() + 0.5 + (RNG.nextDouble() - 0.5) * 0.2,
                    FxUtil.frames("glint", 4), AmbientParticle.Anim.PULSE, false, 0.04f, 0.95f,
                    36 + RNG.nextInt(24), 0, 0, 0, 0.008, 3, 14)
                    .tint(k.r(), k.g() * 0.85f, k.b() * 0.7f).drift(0, 0.025, 0);
            EMBERS.add(ember);
            mc.particleEngine.add(ember);
        }
    }
}
