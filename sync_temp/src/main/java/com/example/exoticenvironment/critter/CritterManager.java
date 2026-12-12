package com.example.exoticenvironment.critter;

import com.example.exoticenvironment.EEConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Spawn, AI, dan despawn semua makhluk. Semua client-side, berjalan di END_CLIENT_TICK. */
public final class CritterManager {
    public static final List<Critter> CRITTERS = new ArrayList<>();

    private static final Random RNG = new Random();
    private static final BlockPos.MutableBlockPos MP = new BlockPos.MutableBlockPos();
    private static ClientLevel lastLevel;
    private static int tickCount;
    private static int birdTimer;
    private static int fishCount, burrowCount, hiddenCount, decorCount, birdCount;
    private static final List<Identifier> WARM = new ArrayList<>();
    private static boolean warmBuilt;

    private CritterManager() {}

    /** Batas jumlah ikut penjaga FPS VanillaGlow (perf turun -> makhluk berkurang). */
    private static int cap(int base) {
        float scale = com.example.vanillaglow.VanillaGlowClient.perf / Math.max(0.25f, com.example.vanillaglow.VGConfig.get().particleScale);
        return Math.round(base * Math.min(1f, scale));
    }

    // ------------------------------------------------------------------ tick utama

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        EEConfig cfg = EEConfig.get();
        if (level == null || player == null || !cfg.enabled || !com.example.vanillaglow.VGConfig.get().exoticEnvironment) {
            CRITTERS.clear();
            lastLevel = null;
            return;
        }
        if (level != lastLevel) {
            CRITTERS.clear();
            lastLevel = level;
            birdTimer = 20 * (10 + RNG.nextInt(20));
            SpeciesRegistry.ensureLoaded();
        }
        if (!SpeciesRegistry.ready()) return;
        tickCount++;
        warmTextures(mc);

        double px = player.getX(), py = player.getY(), pz = player.getZ();
        double despawn2 = (double) cfg.despawnRadius * cfg.despawnRadius;

        fishCount = burrowCount = hiddenCount = decorCount = birdCount = 0;
        Iterator<Critter> it = CRITTERS.iterator();
        while (it.hasNext()) {
            Critter c = it.next();
            c.savePrev();
            switch (c.sp.kind) {
                case FISH -> tickFish(level, c, px, py, pz, cfg);
                case BURROWER -> tickBurrower(level, c, px, py, pz, cfg);
                case DECOR -> tickDecor(level, c);
                case BIRD -> tickBird(c);
            }
            c.tickAnim();
            updateLight(level, c);

            double dx = c.x - px, dy = c.y - py, dz = c.z - pz;
            boolean far = c.sp.kind == Species.Kind.BIRD
                    ? (c.age > 60 && dx * dx + dz * dz > 170.0 * 170.0)
                    : dx * dx + dy * dy + dz * dz > despawn2;
            if (c.dead || far) {
                it.remove();
                continue;
            }
            switch (c.sp.kind) {
                case FISH -> fishCount++;
                case BURROWER -> {
                    if (c.state == Critter.HIDING || c.state == Critter.HIDDEN) hiddenCount++;
                    else burrowCount++;
                }
                case DECOR -> decorCount++;
                case BIRD -> birdCount++;
            }
        }

        if (cfg.fish && fishCount < cap(cfg.maxFish) && tickCount % (fishCount < cap(cfg.maxFish) / 2 ? 4 : 10) == 0) trySpawnFish(level, px, py, pz, cfg);
        // yang sedang sembunyi di pasir tidak memakan jatah spawn (dibatasi sendiri)
        if (cfg.burrowers && burrowCount < cap(cfg.maxBurrowers) && burrowCount + hiddenCount < cap(cfg.maxBurrowers) * 2 && tickCount % 10 == 5) trySpawnGround(level, px, py, pz, cfg, Species.Kind.BURROWER);
        if (cfg.decor && decorCount < cap(cfg.maxDecor) && tickCount % 20 == 15) trySpawnGround(level, px, py, pz, cfg, Species.Kind.DECOR);
        if (cfg.birds && --birdTimer <= 0) {
            birdTimer = (int) (cfg.birdIntervalSeconds * 20 * (0.6 + RNG.nextDouble() * 0.8));
            trySpawnBirds(level, player, cfg);
        }
    }

    /** Muat semua tekstur sedikit demi sedikit di awal supaya tidak ada hitch saat makhluk pertama kali digambar. */
    private static void warmTextures(Minecraft mc) {
        if (!warmBuilt) {
            warmBuilt = true;
            for (Species s : SpeciesRegistry.all()) {
                for (Identifier id : s.textures) WARM.add(id);
            }
        }
        for (int i = 0; i < 2 && !WARM.isEmpty(); i++) {
            Identifier id = WARM.remove(WARM.size() - 1); // burung (paling belakang di species.json) duluan
            mc.getTextureManager().getTexture(id);
            RenderTypes.entityCutout(id);
        }
    }

    // ------------------------------------------------------------------ helper dunia

    private static boolean water(ClientLevel l, double x, double y, double z) {
        MP.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        return l.getFluidState(MP).is(FluidTags.WATER);
    }

    private static boolean isGround(BlockState s) {
        return s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.MUD);
    }

    private static boolean freeCell(ClientLevel l, int x, int y, int z) {
        MP.set(x, y, z);
        BlockState s = l.getBlockState(MP);
        return s.isAir() || !s.getFluidState().isEmpty();
    }

    private static void updateLight(ClientLevel level, Critter c) {
        if (c.sp.kind == Species.Kind.BIRD) return;
        if (--c.lightTimer > 0) return;
        c.lightTimer = 8;
        MP.set(Mth.floor(c.x), Mth.floor(c.y + 0.3), Mth.floor(c.z));
        c.light = LightCoordsUtil.getLightCoords(level, MP);
    }

    private static Species pick(List<Species> pool, double y, String habitat) {
        int total = 0;
        for (Species s : pool) if (fits(s, y, habitat)) total += s.weight;
        if (total <= 0) return null;
        int r = RNG.nextInt(total);
        for (Species s : pool) {
            if (!fits(s, y, habitat)) continue;
            r -= s.weight;
            if (r < 0) return s;
        }
        return null;
    }

    private static boolean fits(Species s, double y, String habitat) {
        if (y < s.minY || y > s.maxY) return false;
        return habitat == null || habitat.equals(s.habitat) || "any".equals(s.habitat);
    }

    // ------------------------------------------------------------------ ikan

    private static boolean fishCellOk(ClientLevel l, double x, double y, double z) {
        return water(l, x, y, z) && water(l, x, y + 0.25, z) && water(l, x, y - 0.1, z);
    }

    private static void tickFish(ClientLevel level, Critter c, double px, double py, double pz, EEConfig cfg) {
        Species s = c.sp;
        double dx = c.x - px, dy = (c.y + 0.2) - (py + 0.9), dz = c.z - pz;
        double d2 = dx * dx + dy * dy + dz * dz;
        float fd = cfg.fishFleeDistance;

        if (c.state != Critter.FLEE) {
            if (d2 < fd * fd) {
                c.state = Critter.FLEE;
                c.turnTimer = 0;
            }
        } else if (d2 > (fd * 1.8) * (fd * 1.8)) {
            c.state = Critter.WANDER;
            c.turnTimer = 0;
        }
        boolean flee = c.state == Critter.FLEE;

        if (--c.turnTimer <= 0) {
            if (flee) {
                c.targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + (RNG.nextFloat() - 0.5f) * 50f;
                c.targetVy = (dy >= 0 ? 1f : -1f) * 0.02f * RNG.nextFloat();
                c.turnTimer = 8 + RNG.nextInt(8);
            } else {
                c.targetYaw = c.yaw + (RNG.nextFloat() - 0.5f) * 140f;
                c.targetVy = (RNG.nextFloat() - 0.5f) * 0.012f;
                c.turnTimer = 30 + RNG.nextInt(60);
            }
        }

        float maxTurn = flee ? 28f : 8f;
        c.yaw += Mth.clamp(Mth.wrapDegrees(c.targetYaw - c.yaw), -maxTurn, maxTurn);
        c.speed += ((flee ? s.fleeSpeed : s.speed) - c.speed) * 0.2f;
        c.vy += (c.targetVy - c.vy) * 0.1f;

        double rad = Math.toRadians(c.yaw);
        double dirX = -Math.sin(rad), dirZ = Math.cos(rad);
        double nx = c.x + dirX * c.speed, nz = c.z + dirZ * c.speed;

        boolean ok = fishCellOk(level, nx, c.y, nz) && water(level, nx + dirX * 0.7, c.y, nz + dirZ * 0.7);
        if (ok) {
            c.x = nx;
            c.z = nz;
        } else {
            // macet (dinding/permukaan): coba belok 90 derajat, kalau tetap macet putar balik
            float side = RNG.nextBoolean() ? 90f : -90f;
            boolean turned = false;
            for (int k = 0; k < 2 && !turned; k++) {
                float ty = c.yaw + (k == 0 ? side : -side);
                double r2 = Math.toRadians(ty);
                double ax = c.x - Math.sin(r2) * Math.max(c.speed, 0.05f) * 3, az = c.z + Math.cos(r2) * Math.max(c.speed, 0.05f) * 3;
                if (fishCellOk(level, ax, c.y, az)) {
                    c.targetYaw = ty;
                    turned = true;
                }
            }
            if (!turned) c.targetYaw = c.yaw + 180f;
            c.turnTimer = 12;
            c.speed *= 0.6f;
        }

        double ny = c.y + c.vy;
        if (fishCellOk(level, c.x, ny, c.z)) {
            c.y = ny;
        } else {
            c.vy = 0f;
            c.targetVy = 0f;
        }
        if (!water(level, c.x, c.y, c.z)) c.dead = true;

        float tp = (float) Math.toDegrees(Math.atan2(-c.vy, Math.max(0.02f, c.speed)));
        c.pitch += (Mth.clamp(tp, -35f, 35f) - c.pitch) * 0.15f;
        c.setAnim(s.move, flee ? s.fleeAnimSpeed : 1f);
    }

    private static void trySpawnFish(ClientLevel level, double px, double py, double pz, EEConfig cfg) {
        List<Species> pool = SpeciesRegistry.of(Species.Kind.FISH);
        if (pool.isEmpty()) return;
        int pyi = Mth.floor(py);
        for (int attempt = 0; attempt < 6; attempt++) {
            double ang = RNG.nextDouble() * Math.PI * 2;
            double r = 8 + RNG.nextDouble() * Math.max(4, cfg.spawnRadius - 8);
            int bx = Mth.floor(px + Math.cos(ang) * r), bz = Mth.floor(pz + Math.sin(ang) * r);
            double cx = bx + 0.5, cz = bz + 0.5;

            // cari permukaan air dari atas: player boleh di darat, di permukaan, atau di bawah air
            int surface = Integer.MIN_VALUE;
            for (int y = pyi + 8; y >= pyi - 28; y--) {
                if (water(level, cx, y + 0.5, cz)) {
                    surface = y;
                    break;
                }
            }
            if (surface == Integer.MIN_VALUE) continue;
            int depth = 0;
            while (depth < 32 && water(level, cx, surface - depth + 0.5, cz)) depth++;
            if (depth < 3) continue;

            double top = surface + 0.1, bottom = surface - depth + 1.6;
            double y = bottom + RNG.nextDouble() * (top - bottom);
            if (!fishCellOk(level, cx, y, cz)) continue;
            Species s = pick(pool, y, null);
            if (s == null) continue;

            int n = s.groupMin + RNG.nextInt(s.groupMax - s.groupMin + 1);
            int variant = RNG.nextInt(s.textures.length);
            float groupYaw = RNG.nextFloat() * 360f;
            for (int i = 0; i < n && fishCount < cap(cfg.maxFish); i++) {
                double sx = cx + (RNG.nextDouble() - 0.5) * 3, sy = y + (RNG.nextDouble() - 0.5) * 1.5, sz = cz + (RNG.nextDouble() - 0.5) * 3;
                if (!fishCellOk(level, sx, sy, sz)) continue;
                Critter c = new Critter(s, variant);
                c.setPos(sx, sy, sz);
                c.yaw = c.oyaw = c.targetYaw = groupYaw + (RNG.nextFloat() - 0.5f) * 30f;
                c.speed = s.speed;
                c.turnTimer = RNG.nextInt(40);
                c.time = RNG.nextFloat() * 2f;
                c.setAnim(s.move, 1f);
                CRITTERS.add(c);
                fishCount++;
            }
            return;
        }
    }

    // ------------------------------------------------------------------ kepiting / dll (sembunyi di pasir)

    private static void tickBurrower(ClientLevel level, Critter c, double px, double py, double pz, EEConfig cfg) {
        Species s = c.sp;
        double dx = c.x - px, dy = (c.y + 0.3) - (py + 0.9), dz = c.z - pz;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float hide = cfg.burrowHideDistance, show = cfg.burrowShowDistance;

        switch (c.state) {
            case Critter.HIDING -> {
                c.burrow += 1f / 12f;
                if (c.burrow >= 1f) {
                    c.burrow = 1f;
                    c.state = Critter.HIDDEN;
                    c.stateTicks = 0;
                    c.hiddenTicks = 0;
                }
                c.moving = false;
            }
            case Critter.HIDDEN -> {
                // muncul lagi: player menjauh 2 detik, atau sudah lama sembunyi dan player tidak terlalu dekat
                c.hiddenTicks++;
                if (dist > show) c.stateTicks++;
                else c.stateTicks = 0;
                if (c.stateTicks > 40 || (c.hiddenTicks > 400 && dist > hide * 1.25f)) {
                    c.state = Critter.EMERGING;
                    puff(level, c);
                }
            }
            case Critter.EMERGING -> {
                c.burrow -= 1f / 16f;
                if (dist < hide * 0.8f) {
                    c.state = Critter.HIDING;
                } else if (c.burrow <= 0f) {
                    c.burrow = 0f;
                    c.state = Critter.WANDER;
                }
            }
            default -> {
                if (dist < hide) {
                    c.state = Critter.HIDING;
                    puff(level, c);
                } else {
                    wanderGround(level, c, s);
                }
            }
        }
        c.setAnim(c.moving ? s.move : s.idle, 1f);
    }

    /** Hiasan dasar laut: diam, hanya animasi idle; hilang kalau tanah/air di bawahnya berubah. */
    private static void tickDecor(ClientLevel level, Critter c) {
        if ((c.age++ & 31) == 0) {
            MP.set(Mth.floor(c.x), c.groundY - 1, Mth.floor(c.z));
            if (!isGround(level.getBlockState(MP)) || !water(level, c.x, c.groundY + 0.4, c.z)) c.dead = true;
        }
        c.setAnim(c.sp.idle, 1f);
    }

    private static void wanderGround(ClientLevel level, Critter c, Species s) {
        if (c.pauseTicks > 0) {
            c.pauseTicks--;
            c.moving = false;
            return;
        }
        if (--c.turnTimer <= 0) {
            c.targetYaw = RNG.nextFloat() * 360f;
            c.turnTimer = 40 + RNG.nextInt(80);
            if (RNG.nextInt(3) == 0) c.pauseTicks = 30 + RNG.nextInt(60);
        }
        c.yaw += Mth.clamp(Mth.wrapDegrees(c.targetYaw - c.yaw), -6f, 6f);
        double rad = Math.toRadians(c.yaw);
        double nx = c.x - Math.sin(rad) * s.speed, nz = c.z + Math.cos(rad) * s.speed;
        int gx = Mth.floor(nx), gz = Mth.floor(nz);
        boolean ok = freeCell(level, gx, c.groundY, gz);
        if (ok) {
            MP.set(gx, c.groundY - 1, gz);
            ok = isGround(level.getBlockState(MP));
        }
        if (ok) {
            c.x = nx;
            c.z = nz;
            c.moving = true;
        } else {
            c.targetYaw = c.yaw + 120f + RNG.nextFloat() * 120f;
            c.turnTimer = 20 + RNG.nextInt(30);
            c.moving = false;
        }
    }

    private static void puff(ClientLevel level, Critter c) {
        MP.set(Mth.floor(c.x), c.groundY - 1, Mth.floor(c.z));
        BlockState st = level.getBlockState(MP);
        if (st.isAir()) return;
        for (int i = 0; i < 6; i++) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, st),
                    c.x + (RNG.nextDouble() - 0.5) * 0.4, c.y + 0.1, c.z + (RNG.nextDouble() - 0.5) * 0.4,
                    0.0, 0.05, 0.0);
        }
    }

    private static boolean nearWater(ClientLevel l, int bx, int gy, int bz) {
        int[][] off = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {4, 0}, {-4, 0}, {0, 4}, {0, -4}};
        for (int[] o : off) {
            if (water(l, bx + o[0] + 0.5, gy - 0.5, bz + o[1] + 0.5)) return true;
        }
        return false;
    }

    private static void trySpawnGround(ClientLevel level, double px, double py, double pz, EEConfig cfg, Species.Kind kind) {
        boolean decor = kind == Species.Kind.DECOR;
        List<Species> pool = SpeciesRegistry.of(kind);
        if (pool.isEmpty()) return;
        int pyi = Mth.floor(py);
        for (int attempt = 0; attempt < 6; attempt++) {
            double ang = RNG.nextDouble() * Math.PI * 2;
            double r = 6 + RNG.nextDouble() * Math.max(4, Math.min(cfg.spawnRadius, 30) - 6);
            int bx = Mth.floor(px + Math.cos(ang) * r), bz = Mth.floor(pz + Math.sin(ang) * r);

            int gy = Integer.MIN_VALUE;
            for (int y = pyi + 6; y >= pyi - 26; y--) {
                MP.set(bx, y, bz);
                BlockState st = level.getBlockState(MP);
                if (isGround(st)) {
                    if (freeCell(level, bx, y + 1, bz)) gy = y + 1;
                    break;
                }
                if (!(st.isAir() || !st.getFluidState().isEmpty())) break;
            }
            if (gy == Integer.MIN_VALUE) continue;

            boolean under = water(level, bx + 0.5, gy + 0.5, bz + 0.5);
            if (decor && !under) continue;                 // hiasan hanya di dasar laut
            if (!under && !nearWater(level, bx, gy, bz)) continue; // pantai harus dekat air
            Species s = pick(pool, gy, under ? null : "shore");
            if (s == null) continue;
            if (!under && !"shore".equals(s.habitat)) continue;

            int n = s.groupMin + RNG.nextInt(s.groupMax - s.groupMin + 1);
            int variant = RNG.nextInt(s.textures.length);
            for (int i = 0; i < n && (decor ? decorCount < cap(cfg.maxDecor) : burrowCount < cap(cfg.maxBurrowers)); i++) {
                int sx = bx + (i == 0 ? 0 : RNG.nextInt(3) - 1), sz = bz + (i == 0 ? 0 : RNG.nextInt(3) - 1);
                if (!freeCell(level, sx, gy, sz)) continue;
                MP.set(sx, gy - 1, sz);
                if (!isGround(level.getBlockState(MP))) continue;
                Critter c = new Critter(s, variant);
                c.groundY = gy;
                c.setPos(sx + 0.2 + RNG.nextDouble() * 0.6, gy + 0.01, sz + 0.2 + RNG.nextDouble() * 0.6);
                c.yaw = c.oyaw = c.targetYaw = RNG.nextFloat() * 360f;
                c.turnTimer = RNG.nextInt(60);
                c.time = RNG.nextFloat() * 2f;
                CRITTERS.add(c);
                if (decor) decorCount++;
                else burrowCount++;
            }
            return;
        }
    }

    // ------------------------------------------------------------------ burung

    private static void tickBird(Critter c) {
        c.age++;
        if (c.pattern == Critter.PAT_CIRCLE) {
            c.angle += c.angVel;
            c.x = c.cx + Math.cos(c.angle) * c.radius;
            c.z = c.cz + Math.sin(c.angle) * c.radius;
            if (++c.stateTicks >= c.circleTicks) { // selesai berputar: lurus keluar searah gerak
                c.pattern = Critter.PAT_LINE;
                c.vx = c.x - c.ox;
                c.vz = c.z - c.oz;
                c.bx = c.x;
                c.bz = c.z;
                c.weaveAmp = 0f;
                c.maxAge = c.age + 300;
            }
        } else {
            c.bx += c.vx;
            c.bz += c.vz;
            double w = c.weaveAmp == 0f ? 0.0 : Math.sin(c.age * c.weaveFreq + c.phase) * c.weaveAmp;
            c.x = c.bx + c.perpX * w;
            c.z = c.bz + c.perpZ * w;
            if (c.pattern == Critter.PAT_APPROACH) { // terbang menuju pusat lingkaran lalu mulai berputar
                double ddx = c.x - c.cx, ddz = c.z - c.cz;
                if (ddx * ddx + ddz * ddz <= (double) c.radius * c.radius) {
                    c.pattern = Critter.PAT_CIRCLE;
                    c.angle = (float) Math.atan2(ddz, ddx);
                    c.radius = (float) Math.sqrt(ddx * ddx + ddz * ddz);
                    double spd = Math.sqrt(c.vx * c.vx + c.vz * c.vz) * 0.8;
                    double sign = (ddx * c.vz - ddz * c.vx) >= 0 ? 1.0 : -1.0;
                    c.angVel = (float) (sign * spd / Math.max(4f, c.radius));
                    c.stateTicks = 0;
                    c.weaveAmp = 0f;
                }
            }
        }
        double bob = Math.sin(c.age * 0.04 + c.phase) * 0.6;
        if (c.weaveAmp > 0f) bob += Math.sin(c.age * c.weaveFreq * 0.7 + c.phase) * 1.2;
        c.y = c.baseY + bob;

        // hadap sesuai arah gerak, miring sedikit sesuai naik/turun
        double mx = c.x - c.ox, mz = c.z - c.oz;
        double horiz = Math.sqrt(mx * mx + mz * mz);
        if (horiz > 0.001) {
            float target = (float) Math.toDegrees(Math.atan2(-mx, mz));
            c.yaw += Mth.clamp(Mth.wrapDegrees(target - c.yaw), -9f, 9f);
        }
        float tp = (float) Math.toDegrees(Math.atan2(-(c.y - c.oy), Math.max(0.05, horiz)));
        c.pitch += (Mth.clamp(tp, -25f, 25f) - c.pitch) * 0.1f;

        if (c.age > c.maxAge) c.dead = true;
        // burung yang berputar lebih banyak meluncur (soaring), yang lewat lebih banyak mengepak
        int cyc = (c.age + (int) (c.phase * 10f)) % 120;
        boolean glide = c.sp.glide != null && (c.pattern == Critter.PAT_CIRCLE ? cyc >= 25 : cyc >= 80);
        c.setAnim(glide ? c.sp.glide : c.sp.move, 1f);
    }

    private static void trySpawnBirds(ClientLevel level, LocalPlayer player, EEConfig cfg) {
        List<Species> pool = SpeciesRegistry.of(Species.Kind.BIRD);
        if (pool.isEmpty() || level.dimension() != Level.OVERWORLD) return;
        long t = level.getDefaultClockTime() % 24000L;
        if (t < 500 || t > 11000) return;                 // hanya siang hari
        if (level.getRainLevel(1f) > 0.3f) return;        // tidak saat hujan
        if (player.isUnderWater()) return;
        MP.set(Mth.floor(player.getX()), Mth.floor(player.getEyeY()), Mth.floor(player.getZ()));
        if (!level.canSeeSky(MP)) return;                 // player harus di bawah langit terbuka

        Species s = pick(pool, 0, null);
        if (s == null) return;
        int n = RNG.nextFloat() < s.soloChance ? 1 : s.groupMin + RNG.nextInt(s.groupMax - s.groupMin + 1);
        n = Math.min(n, cap(cfg.maxBirds) - birdCount);
        if (n <= 0) return;

        // pilih pola terbang menurut bobot: 0 lewat di atas, 1 menyeberang kiri-kanan, 2 berputar, 3 rendah, 4 zig-zag
        int[] w = {s.wPass, s.wCross, s.wCircle, s.wSkim, s.wZigzag};
        int total = 0;
        for (int x : w) total += Math.max(0, x);
        int pat = 0;
        if (total > 0) {
            int r = RNG.nextInt(total);
            for (int i = 0; i < w.length; i++) {
                r -= Math.max(0, w[i]);
                if (r < 0) {
                    pat = i;
                    break;
                }
            }
        }

        double px = player.getX(), py = player.getY(), pz = player.getZ();
        double yawP = Math.toRadians(player.getYRot());
        double lookX = -Math.sin(yawP), lookZ = Math.cos(yawP);
        double rightX = -lookZ, rightZ = lookX;
        float speed = s.flySpeed * (0.85f + RNG.nextFloat() * 0.3f);
        double alt = s.altMin + RNG.nextDouble() * (s.altMax - s.altMin);

        double sx, sz, dirX, dirZ, baseY, startDist;
        double cxC = 0, czC = 0;
        float radius = 0f, weaveAmp = 0f, weaveFreq = 0f;
        int circleTicks = 0;
        switch (pat) {
            case 1 -> { // menyeberang di depan player, kiri ke kanan atau sebaliknya
                double side = RNG.nextBoolean() ? 1 : -1, ahead = 28 + RNG.nextDouble() * 22;
                startDist = 85;
                sx = px + lookX * ahead - rightX * side * startDist;
                sz = pz + lookZ * ahead - rightZ * side * startDist;
                double a = (RNG.nextDouble() - 0.5) * 0.3;
                dirX = (rightX * Math.cos(a) - rightZ * Math.sin(a)) * side;
                dirZ = (rightX * Math.sin(a) + rightZ * Math.cos(a)) * side;
                baseY = py + alt * (0.55 + RNG.nextDouble() * 0.3);
            }
            case 2 -> { // berputar (soaring) di sekitar titik dekat player
                double a0 = RNG.nextDouble() * Math.PI * 2, dc = 18 + RNG.nextDouble() * 22;
                cxC = px + Math.cos(a0) * dc;
                czC = pz + Math.sin(a0) * dc;
                radius = 12f + RNG.nextFloat() * 14f;
                double a1 = RNG.nextDouble() * Math.PI * 2;
                startDist = 85;
                sx = cxC + Math.cos(a1) * startDist;
                sz = czC + Math.sin(a1) * startDist;
                dirX = cxC - sx;
                dirZ = czC - sz;
                double l = Math.sqrt(dirX * dirX + dirZ * dirZ);
                dirX /= l;
                dirZ /= l;
                baseY = py + alt;
                circleTicks = 500 + RNG.nextInt(700);
            }
            case 3 -> { // terbang rendah
                double side = RNG.nextBoolean() ? 1 : -1, ahead = 12 + RNG.nextDouble() * 20;
                startDist = 75;
                sx = px + lookX * ahead - rightX * side * startDist;
                sz = pz + lookZ * ahead - rightZ * side * startDist;
                dirX = rightX * side;
                dirZ = rightZ * side;
                baseY = py + 7 + RNG.nextDouble() * 7;
            }
            case 4 -> { // zig-zag, burung kecil yang lincah
                double side = RNG.nextBoolean() ? 1 : -1, ahead = 12 + RNG.nextDouble() * 16;
                startDist = 60;
                sx = px + lookX * ahead - rightX * side * startDist;
                sz = pz + lookZ * ahead - rightZ * side * startDist;
                dirX = rightX * side;
                dirZ = rightZ * side;
                baseY = py + 8 + RNG.nextDouble() * 10;
                weaveAmp = 3f + RNG.nextFloat() * 4f;
                weaveFreq = 0.12f + RNG.nextFloat() * 0.08f;
                speed *= 0.9f;
            }
            default -> { // lewat tepat di atas player
                double ang = RNG.nextDouble() * Math.PI * 2;
                startDist = 95;
                sx = px + Math.cos(ang) * startDist;
                sz = pz + Math.sin(ang) * startDist;
                double off = (RNG.nextDouble() - 0.5) * 20;
                double tx = px - Math.sin(ang) * off, tz = pz + Math.cos(ang) * off;
                dirX = tx - sx;
                dirZ = tz - sz;
                double l = Math.sqrt(dirX * dirX + dirZ * dirZ);
                dirX /= l;
                dirZ /= l;
                baseY = Math.min(py + alt, 300);
            }
        }
        baseY = Math.min(baseY, 300);
        int maxAge = (int) ((2 * startDist + 30) / speed) + (pat == 2 ? circleTicks : 0);
        float yaw = (float) Math.toDegrees(Math.atan2(-dirX, dirZ));
        int variant = RNG.nextInt(s.textures.length);

        for (int i = 0; i < n; i++) {
            // formasi V: yang pertama di depan, sisanya bergantian kiri/kanan makin ke belakang
            double spacing = 2.0 + 1.3 * s.scale;
            int rank = (i + 1) / 2;
            double side = (i == 0 ? 0 : (i % 2 == 1 ? 1 : -1) * rank * spacing) + (RNG.nextDouble() - 0.5) * 0.6;
            double back = rank * spacing * 0.9 + (RNG.nextDouble() - 0.5) * 0.6;
            Critter c = new Critter(s, variant);
            c.setPos(sx + (-dirZ) * side - dirX * back, baseY, sz + dirX * side - dirZ * back);
            c.baseY = baseY + (RNG.nextDouble() - 0.5) * 2;
            c.bx = c.x;
            c.bz = c.z;
            c.vx = dirX * speed;
            c.vz = dirZ * speed;
            c.perpX = -dirZ;
            c.perpZ = dirX;
            c.weaveAmp = weaveAmp;
            c.weaveFreq = weaveFreq;
            c.pattern = pat == 2 ? Critter.PAT_APPROACH : Critter.PAT_LINE;
            c.cx = cxC;
            c.cz = czC;
            c.radius = radius + (float) (RNG.nextDouble() - 0.5) * 3f;
            c.circleTicks = circleTicks;
            c.yaw = c.oyaw = yaw;
            c.state = Critter.FLY;
            c.maxAge = maxAge;
            c.phase = RNG.nextFloat() * 6.28f;
            c.time = RNG.nextFloat();
            c.setAnim(s.move, 1f);
            CRITTERS.add(c);
            birdCount++;
        }
    }
}
