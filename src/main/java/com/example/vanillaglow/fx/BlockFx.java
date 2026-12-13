package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.WorldSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Efek blok kecil (gaya "subtle"): asap obor/lilin, asap + percikan tungku, bara lava,
 * uap lava saat hujan, dan debu halus di sekitar blok redstone/glowstone.
 * Kode orisinal, pakai sprite bawaan mod ini (mist, glint). Blok dicari lewat sampel acak seperti LightFx.
 */
public final class BlockFx {
    private BlockFx() {}

    private enum Kind { TORCH, CANDLE, FURNACE, BLAST, LAVA, REDSTONE, GLOWSTONE }

    private static final Map<BlockPos, Kind> KNOWN = new HashMap<>();
    private static final List<AmbientParticle> LIVE = new ArrayList<>();
    private static final Random RNG = FxUtil.RNG;
    private static Object lastLevel;

    private static Kind kind(BlockState st) {
        if (st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH) || st.is(Blocks.SOUL_TORCH) || st.is(Blocks.SOUL_WALL_TORCH)) return Kind.TORCH;
        if (st.is(BlockTags.CANDLES) && st.hasProperty(BlockStateProperties.LIT) && st.getValue(BlockStateProperties.LIT)) return Kind.CANDLE;
        if ((st.is(Blocks.FURNACE) || st.is(Blocks.SMOKER)) && st.getValue(BlockStateProperties.LIT)) return Kind.FURNACE;
        if (st.is(Blocks.BLAST_FURNACE) && st.getValue(BlockStateProperties.LIT)) return Kind.BLAST;
        if (st.is(Blocks.LAVA)) return Kind.LAVA;
        if (st.is(Blocks.REDSTONE_BLOCK)) return Kind.REDSTONE;
        if (st.is(Blocks.GLOWSTONE)) return Kind.GLOWSTONE;
        return null;
    }

    public static void tick(Minecraft mc, WorldSampler.Sample s, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null || !cfg.blockFx) { KNOWN.clear(); return; }
        if (lastLevel != level) { KNOWN.clear(); LIVE.clear(); lastLevel = level; }
        LIVE.removeIf(x -> !x.isAlive());

        // cari blok baru: 50 sampel acak tiap 8 tick
        int cap = Math.max(6, Math.round(40 * perf));
        if (p.tickCount % 8 == 0 && KNOWN.size() < cap) {
            int found = 0;
            for (int i = 0; i < 50 && found < 3; i++) {
                BlockPos pos = BlockPos.containing(p.getX() + (RNG.nextDouble() - 0.5) * 26,
                        p.getY() + RNG.nextInt(14) - 6, p.getZ() + (RNG.nextDouble() - 0.5) * 26);
                if (KNOWN.containsKey(pos)) continue;
                Kind k = kind(level.getBlockState(pos));
                if (k == null || !allowed(k, cfg)) continue;
                if (k == Kind.LAVA && !level.getBlockState(pos.above()).isAir()) continue;   // hanya permukaan lava
                KNOWN.put(pos, k);
                found++;
            }
        }

        // buang blok yang sudah hilang / terlalu jauh (dicek tiap 30 tick)
        if (p.tickCount % 30 == 0) {
            KNOWN.entrySet().removeIf(e -> {
                BlockPos pos = e.getKey();
                if (pos.distToCenterSqr(p.getX(), p.getY(), p.getZ()) > 32 * 32) return true;
                return kind(level.getBlockState(pos)) != e.getValue();
            });
        }

        KNOWN.values().removeIf(k -> !allowed(k, cfg));   // toggle langsung berlaku

        int partCap = Math.round(60 * perf);
        boolean raining = s.rain() > 0.3f;
        for (var en : KNOWN.entrySet()) {
            if (LIVE.size() >= partCap) break;
            BlockPos pos = en.getKey();
            double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
            switch (en.getValue()) {
                case TORCH -> { if (RNG.nextInt(34) == 0) smoke(mc, cx, pos.getY() + 0.85, cz, 0.07f, 0.16f); }
                case CANDLE -> { if (RNG.nextInt(46) == 0) smoke(mc, cx, pos.getY() + 0.65, cz, 0.05f, 0.13f); }
                case FURNACE -> {
                    if (RNG.nextInt(14) == 0) smoke(mc, cx + (RNG.nextDouble() - 0.5) * 0.4, pos.getY() + 1.05, cz + (RNG.nextDouble() - 0.5) * 0.4, 0.10f, 0.22f);
                }
                case BLAST -> {
                    if (RNG.nextInt(12) == 0) smoke(mc, cx, pos.getY() + 1.05, cz, 0.11f, 0.24f);
                    if (RNG.nextInt(9) == 0) spark(mc, cx + (RNG.nextDouble() - 0.5) * 0.5, pos.getY() + 1.0, cz + (RNG.nextDouble() - 0.5) * 0.5, 1f, 0.6f, 0.25f, 0.03);
                }
                case LAVA -> {
                    if (RNG.nextInt(26) == 0) spark(mc, pos.getX() + RNG.nextDouble(), pos.getY() + 1.0, pos.getZ() + RNG.nextDouble(), 1f, 0.5f, 0.15f, 0.02);
                    // uap: lava di bawah langit terbuka saat hujan
                    if (raining && RNG.nextInt(7) == 0 && level.canSeeSky(pos.above()))
                        steam(mc, pos.getX() + RNG.nextDouble(), pos.getY() + 1.05, pos.getZ() + RNG.nextDouble());
                }
                case REDSTONE -> { if (RNG.nextInt(30) == 0) blockDust(mc, pos, 1f, 0.22f, 0.18f); }
                case GLOWSTONE -> { if (RNG.nextInt(36) == 0) blockDust(mc, pos, 1f, 0.88f, 0.45f); }
            }
        }
    }

    private static boolean allowed(Kind k, VGConfig cfg) {
        return switch (k) {
            case TORCH, CANDLE -> cfg.torchSmoke;
            case FURNACE, BLAST -> cfg.furnaceFx;
            case LAVA -> cfg.lavaFx;
            case REDSTONE, GLOWSTONE -> cfg.blockDust;
        };
    }

    private static void add(Minecraft mc, AmbientParticle ap) {
        LIVE.add(ap);
        mc.particleEngine.add(ap);
    }

    /** Asap tipis abu-abu: naik pelan, membesar, memudar. */
    private static void smoke(Minecraft mc, double x, double y, double z, float size, float alpha) {
        add(mc, new AmbientParticle(mc.level, x, y, z, FxUtil.one("mist_" + RNG.nextInt(3)),
                AmbientParticle.Anim.NONE, false, size, alpha, 50 + RNG.nextInt(30),
                0, 0, 0, 0.004, 8, 30)
                .tint(0.55f, 0.55f, 0.58f).drift(0, 0.018, 0).growTo(2.6f).spin((RNG.nextFloat() - 0.5f) * 0.04f));
    }

    /** Uap putih: lebih besar dan lebih lambat dari asap. */
    private static void steam(Minecraft mc, double x, double y, double z) {
        add(mc, new AmbientParticle(mc.level, x, y, z, FxUtil.one("mist_" + RNG.nextInt(3)),
                AmbientParticle.Anim.NONE, false, 0.16f, 0.26f, 40 + RNG.nextInt(30),
                0, 0, 0, 0.005, 6, 25)
                .tint(0.95f, 0.95f, 1f).drift(0, 0.03, 0).growTo(3.2f));
    }

    /** Bara kecil bercahaya yang naik lalu padam. */
    private static void spark(Minecraft mc, double x, double y, double z, float r, float g, float b, double rise) {
        add(mc, new AmbientParticle(mc.level, x, y, z, FxUtil.frames("glint", 4),
                AmbientParticle.Anim.PULSE, false, 0.035f, 0.95f, 24 + RNG.nextInt(20),
                (RNG.nextDouble() - 0.5) * 0.02, 0, (RNG.nextDouble() - 0.5) * 0.02, 0.006, 2, 12)
                .tint(r, g, b).drift(0, rise, 0));
    }

    /** Debu halus yang melayang dari permukaan blok. */
    private static void blockDust(Minecraft mc, BlockPos pos, float r, float g, float b) {
        double x = pos.getX() + RNG.nextDouble(), y = pos.getY() + RNG.nextDouble(), z = pos.getZ() + RNG.nextDouble();
        // dorong keluar ke salah satu sisi supaya tidak muncul di dalam blok
        switch (RNG.nextInt(3)) {
            case 0 -> x = pos.getX() + (RNG.nextBoolean() ? -0.05 : 1.05);
            case 1 -> y = pos.getY() + (RNG.nextBoolean() ? -0.05 : 1.05);
            default -> z = pos.getZ() + (RNG.nextBoolean() ? -0.05 : 1.05);
        }
        add(mc, new AmbientParticle(mc.level, x, y, z, FxUtil.frames("glint", 4),
                AmbientParticle.Anim.PULSE, false, 0.03f, 0.85f, 30 + RNG.nextInt(20),
                0, 0, 0, 0.004, 5, 15)
                .tint(r, g, b).drift(0, 0.004, 0));
    }
}
