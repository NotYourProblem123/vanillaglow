package com.example.vanillaglow.fx;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.WorldSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Client-only WeatherGlass surface effects. These are world-space particles, not a screen shader. */
public final class GlassFx {
    private static final Random RNG = new Random();
    private enum Kind { RAIN, SNOW, FROST, DUST, BREATH, CONDENSATION, DRIP }
    private record Tracked(AmbientParticle particle, Kind kind) {}
    /** A point constrained to one of the four vertical glass faces. */
    private record Surface(double x, double y, double z, int face) {}
    private static final List<Tracked> ACTIVE = new ArrayList<>();
    private static Object lastLevel;
    private static int tick;
    private static int rainCd, snowCd, frostCd, dustCd, breathCd, dripCd, condensationCd;
    private GlassFx() {}

    public static void tick(Minecraft mc, WorldSampler.Sample sample, VGConfig cfg, float perf) {
        if (mc.level == null || mc.player == null) return;
        if (lastLevel != mc.level) {
            clearAll(); lastLevel = mc.level;
            rainCd = snowCd = frostCd = dustCd = breathCd = dripCd = condensationCd = 0;
        }
        ACTIVE.removeIf(p -> !p.particle().isAlive());
        ACTIVE.removeIf(p -> {
            if (enabled(p.kind(), cfg)) return false;
            p.particle().remove(); return true;
        });
        if (!anyEnabled(cfg)) { clearAll(); return; }

        tick++;
        if (tick % 3 != 0 || ACTIVE.size() > 110) return;
        double intensity = Math.max(0.1, Math.min(1.5, cfg.glassEffectIntensity));
        int cap = Math.max(1, Math.round(30 * perf * (float) intensity));
        if (ACTIVE.size() >= cap) return;

        boolean wet = sample.overworld() && sample.rain() > 0.12f;
        boolean cold = sample.coldBias() > 0.48f;
        boolean dry = sample.rain() < 0.08f;
        boolean dark = sample.daylight() < 0.28f;
        if (rainCd > 0) rainCd--; if (snowCd > 0) snowCd--; if (frostCd > 0) frostCd--;
        if (dustCd > 0) dustCd--; if (breathCd > 0) breathCd--; if (dripCd > 0) dripCd--; if (condensationCd > 0) condensationCd--;

        BlockPos origin = mc.player.blockPosition();
        for (int attempt = 0; attempt < 8 && ACTIVE.size() < cap; attempt++) {
            int x = origin.getX() + RNG.nextInt(13) - 6;
            int y = origin.getY() + RNG.nextInt(9) - 4;
            int z = origin.getZ() + RNG.nextInt(13) - 6;
            BlockPos glassPos = new BlockPos(x, y, z);
            BlockState glass = mc.level.getBlockState(glassPos);
            if (!isGlass(glass)) continue;
            // Rain, condensation and frost form on vertical panes; horizontal faces are deliberately skipped.
            double v = 0.12 + RNG.nextDouble() * 0.76;
            Surface s = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(glass.getBlock()).getPath().contains("glass_pane")
                    ? paneSurface(glass, x, y, z, v)
                    : surface(x, y, z, RNG.nextInt(4), 0.10 + RNG.nextDouble() * 0.80, v);
            if (s == null) continue;
            boolean rainHere = wet && mc.level.isRainingAt(mc.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, glassPos));

            if (rainHere && cfg.glassRain && rainCd == 0 && RNG.nextFloat() < 0.55f) {
                spawnDroplet(mc, Kind.RAIN, s, 0.010f + RNG.nextFloat() * 0.008f,
                        0.68f + RNG.nextFloat() * 0.20f, 100 + RNG.nextInt(65), 0.0045 + RNG.nextDouble() * 0.0035);
                rainCd = Math.max(2, (int)(5 / intensity));
            }
            if (rainHere && cfg.glassDrips && dripCd == 0 && RNG.nextFloat() < 0.14f && ACTIVE.size() < cap) {
                spawnDroplet(mc, Kind.DRIP, s, 0.016f + RNG.nextFloat() * 0.009f, 0.82f,
                        145 + RNG.nextInt(55), 0.009 + RNG.nextDouble() * 0.004);
                dripCd = Math.max(10, (int)(30 / intensity));
            }
            if (cold && cfg.glassSnow && snowCd == 0 && RNG.nextFloat() < 0.20f && ACTIVE.size() < cap) {
                spawn(mc, Kind.SNOW, s.x(), s.y(), s.z(), "glass_frost", 0.022f, 0.60f, 115,
                        0, -0.0008, 0, 0.0002, 0.80f, 0.90f, 1f);
                snowCd = Math.max(6, (int)(22 / intensity));
            }
            if (cold && cfg.glassFrost && frostCd == 0 && (wet || dark) && RNG.nextFloat() < 0.28f) {
                spawnFrostCrystal(mc, s, intensity, cap);
                frostCd = Math.max(14, (int)(44 / intensity));
            }
            if (cold && cfg.glassCondensation && condensationCd == 0 && (wet || dark) && RNG.nextFloat() < 0.30f) {
                spawnCondensationPatch(mc, s, intensity, cap);
                condensationCd = Math.max(8, (int)(26 / intensity));
            }
            if (dry && cfg.glassDust && dustCd == 0 && RNG.nextFloat() < 0.15f && ACTIVE.size() < cap) {
                spawn(mc, Kind.DUST, s.x(), s.y(), s.z(), "glass_dust", 0.022f, 0.36f, 100,
                        0, 0.0001, 0, 0.0005, 0.82f, 0.72f, 0.52f);
                dustCd = Math.max(8, (int)(28 / intensity));
            }
            if ((cold || dark) && cfg.glassBreath && breathCd == 0 && RNG.nextFloat() < 0.10f && ACTIVE.size() < cap) {
                spawn(mc, Kind.BREATH, s.x(), s.y(), s.z(), "mist_0", 0.065f, 0.15f, 70,
                        0, 0.0002, 0, 0.0007, 0.78f, 0.88f, 0.96f);
                breathCd = Math.max(18, (int)(52 / intensity));
            }
        }
    }

    private static Surface surface(int x, int y, int z, int face, double u, double v) {
        return switch (face) {
            case 0 -> new Surface(x + 0.002, y + v, z + u, face);
            case 1 -> new Surface(x + 0.998, y + v, z + u, face);
            case 2 -> new Surface(x + u, y + v, z + 0.002, face);
            default -> new Surface(x + u, y + v, z + 0.998, face);
        };
    }

    /** Glass pane tipis di tengah blok: tempel ke salah satu lengan yang tersambung. */
    private static Surface paneSurface(BlockState st, int x, int y, int z, double v) {
        var sides = List.of(BlockStateProperties.NORTH, BlockStateProperties.SOUTH,
                BlockStateProperties.WEST, BlockStateProperties.EAST);
        List<Integer> arms = new ArrayList<>();
        for (int i = 0; i < 4; i++)
            if (st.hasProperty(sides.get(i)) && st.getValue(sides.get(i))) arms.add(i);
        if (arms.isEmpty()) return null;
        int arm = arms.get(RNG.nextInt(arms.size()));
        double u = (arm % 2 == 0 ? 0.0 : 0.5) + RNG.nextDouble() * 0.5;
        boolean front = RNG.nextBoolean();
        double depth = front ? 7.0 / 16 - 0.002 : 9.0 / 16 + 0.002;
        return arm < 2 ? new Surface(x + depth, y + v, z + u, front ? 0 : 1)
                       : new Surface(x + u, y + v, z + depth, front ? 2 : 3);
    }

    /** Offset along the glass plane, never along its outward normal. */
    private static Surface offset(Surface s, double along, double vertical) {
        return switch (s.face()) {
            case 0, 1 -> new Surface(s.x(), s.y() + vertical, s.z() + along, s.face());
            default -> new Surface(s.x() + along, s.y() + vertical, s.z(), s.face());
        };
    }

    private static void spawnDroplet(Minecraft mc, Kind kind, Surface s, float size, float alpha, int life, double speed) {
        // A droplet starts as a bead, elongates as it travels down, and stays on the same glass plane.
        AmbientParticle p = new AmbientParticle(mc.level, s.x(), s.y(), s.z(), FxUtil.one("glass_drop"),
                AmbientParticle.Anim.NONE, false, size, alpha, life, 0, 0, 0, 0, 3, 24)
                .tint(0.72f, 0.86f, 0.98f).drift(0, -speed, 0).growTo(1.55f);
        ACTIVE.add(new Tracked(p, kind)); mc.particleEngine.add(p);
    }

    /** Small branching six-arm frost crystals with irregular side twigs. */
    private static void spawnFrostCrystal(Minecraft mc, Surface center, double intensity, int cap) {
        int arms = 6;
        spawn(mc, Kind.FROST, center.x(), center.y(), center.z(), "glass_frost", 0.032f, 0.30f, 185,
                0, 0, 0, 0, 0.76f, 0.89f, 1f);
        double radius = 0.11 + RNG.nextDouble() * 0.08;
        for (int arm = 0; arm < arms && ACTIVE.size() < cap; arm++) {
            double a = Math.PI * 2 * arm / arms;
            double dx = Math.cos(a), dy = Math.sin(a);
            for (int step = 1; step <= 3 && ACTIVE.size() < cap; step++) {
                double d = radius * step / 3.0;
                Surface q = offset(center, dx * d, dy * d);
                spawn(mc, Kind.FROST, q.x(), q.y(), q.z(), "glass_frost", 0.012f + step * 0.002f,
                        0.22f, 165 + step * 12, 0, 0, 0, 0, 0.78f, 0.91f, 1f);
                if (step == 2 && ACTIVE.size() + 1 < cap) {
                    double side = (RNG.nextBoolean() ? 1 : -1) * 0.045;
                    Surface twig = offset(q, -dy * side, dx * side);
                    spawn(mc, Kind.FROST, twig.x(), twig.y(), twig.z(), "glass_frost", 0.010f,
                            0.18f, 145, 0, 0, 0, 0, 0.82f, 0.93f, 1f);
                }
            }
        }
    }

    /** Broad, soft-edged condensation patch made from many tiny beads with varied opacity. */
    private static void spawnCondensationPatch(Minecraft mc, Surface center, double intensity, int cap) {
        int count = Math.min(10, Math.max(4, (int)(6 * intensity)));
        for (int i = 0; i < count && ACTIVE.size() < cap; i++) {
            double a = RNG.nextDouble() * Math.PI * 2;
            double radius = Math.sqrt(RNG.nextDouble()) * (0.12 + 0.08 * intensity);
            Surface q = offset(center, Math.cos(a) * radius, Math.sin(a) * radius * 0.72);
            float size = 0.007f + RNG.nextFloat() * 0.010f;
            float alpha = 0.07f + RNG.nextFloat() * 0.13f;
            spawn(mc, Kind.CONDENSATION, q.x(), q.y(), q.z(), "glass_drop", size, alpha,
                    220 + RNG.nextInt(100), 0, 0, 0, 0.0001, 0.76f, 0.88f, 0.98f);
        }
    }

    private static boolean isGlass(BlockState state) {
        if (state == null || state.isAir()) return false;
        for (Class<?> type = state.getBlock().getClass(); type != null; type = type.getSuperclass()) {
            String name = type.getSimpleName();
            if (name.contains("GlassBlock") || name.contains("GlassPaneBlock") || name.equals("AbstractGlassBlock")) return true;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return id.equals("glass") || id.endsWith("_glass") || id.contains("glass_pane") || id.contains("stained_glass");
    }

    private static void spawn(Minecraft mc, Kind kind, double x, double y, double z, String sprite, float size,
                              float alpha, int life, double vx, double vy, double vz, double jitter,
                              float r, float g, float b) {
        if (mc.level == null || ACTIVE.size() >= 120) return;
        AmbientParticle p = new AmbientParticle(mc.level, x, y, z, FxUtil.one(sprite),
                AmbientParticle.Anim.PULSE, false, size, alpha, life, vx, vy, vz, jitter, 5, 24)
                .tint(r, g, b).drift(vx, vy, vz);
        ACTIVE.add(new Tracked(p, kind)); mc.particleEngine.add(p);
    }

    private static void clearAll() { ACTIVE.forEach(p -> p.particle().remove()); ACTIVE.clear(); }
    private static boolean enabled(Kind k, VGConfig c) {
        return switch (k) {
            case RAIN -> c.glassRain; case SNOW -> c.glassSnow; case FROST -> c.glassFrost;
            case DUST -> c.glassDust; case BREATH -> c.glassBreath; case CONDENSATION -> c.glassCondensation; case DRIP -> c.glassDrips;
        };
    }
    private static boolean anyEnabled(VGConfig c) {
        return c.glassRain || c.glassSnow || c.glassFrost || c.glassDust || c.glassBreath || c.glassCondensation || c.glassDrips;
    }
}
