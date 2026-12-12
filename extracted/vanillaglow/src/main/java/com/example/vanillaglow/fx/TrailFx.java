package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Jejak putih di belakang ujung sayap elytra, dibuat mulus:
 *  - posisi ujung sayap dihitung dari arah terbang (bukan yaw mentah) lalu dihaluskan,
 *  - 4 titik terakhir per sayap disambung dengan kurva Catmull-Rom,
 *  - puff disebar tiap ~0.3 blok sepanjang kurva, jadi garis tetap menyambung di kecepatan berapa pun.
 * Jejak ~1 tick di belakang ujung sayap (butuh titik ke-4 untuk kurva).
 */
public final class TrailFx {
    private TrailFx() {}

    private static final double WING = 0.85;      // jarak ujung sayap dari tengah badan
    private static final int LIFE = 30;

    private static final class Hist {
        final double[][] l = new double[4][3], r = new double[4][3];
        int count;
        int lastSeen;
        double rx = 1, rz = 0;                    // vektor "kanan" yang sudah dihaluskan
    }

    private static final Map<UUID, Hist> MAP = new HashMap<>();
    private static int tickNo;
    private static Object lastLevel;

    public static void tick(Minecraft mc, VGConfig cfg, float perf) {
        var level = mc.level;
        var me = mc.player;
        if (level == null || me == null || !cfg.elytraTrail) { MAP.clear(); return; }
        if (lastLevel != level) { MAP.clear(); lastLevel = level; }
        tickNo++;

        double spacing = perf < 0.5f ? 0.5 : 0.3;

        for (var pl : level.players()) {
            if (!pl.isFallFlying() || pl.distanceToSqr(me) > 48 * 48) continue;
            double vx = pl.getX() - pl.xo, vy = pl.getY() - pl.yo, vz = pl.getZ() - pl.zo;
            if (Math.sqrt(vx * vx + vy * vy + vz * vz) < 0.35) { MAP.remove(pl.getUUID()); continue; }

            Hist h = MAP.computeIfAbsent(pl.getUUID(), k -> new Hist());
            h.lastSeen = tickNo;

            // vektor kanan dari arah terbang (lebih halus daripada yaw), lalu low-pass
            double hs = Math.hypot(vx, vz), nrx, nrz;
            if (hs > 0.1) { nrx = -vz / hs; nrz = vx / hs; }
            else { double yaw = Math.toRadians(pl.getYRot()); nrx = -Math.cos(yaw); nrz = -Math.sin(yaw); }
            h.rx += (nrx - h.rx) * 0.5;
            h.rz += (nrz - h.rz) * 0.5;
            double len = Math.hypot(h.rx, h.rz);
            if (len > 1e-4) { h.rx /= len; h.rz /= len; }

            // geser riwayat, masukkan titik baru
            shift(h.l); shift(h.r);
            double cy = pl.getY() + 0.5;
            set(h.l[3], pl.getX() - h.rx * WING, cy, pl.getZ() - h.rz * WING);
            set(h.r[3], pl.getX() + h.rx * WING, cy, pl.getZ() + h.rz * WING);
            h.count = Math.min(4, h.count + 1);
            if (dist(h.l[2], h.l[3]) > 8) { h.count = 1; continue; }     // teleport: mulai ulang
            if (h.count < 4) continue;

            emit(mc, h.l, spacing);
            emit(mc, h.r, spacing);
        }
        // buang riwayat pemain yang tidak terbang lagi
        for (Iterator<Map.Entry<UUID, Hist>> it = MAP.entrySet().iterator(); it.hasNext();) {
            if (tickNo - it.next().getValue().lastSeen > 5) it.remove();
        }
    }

    /** Sebar puff sepanjang kurva Catmull-Rom dari P1 ke P2 (P0 dan P3 tetangga). */
    private static void emit(Minecraft mc, double[][] p, double spacing) {
        double seg = dist(p[1], p[2]);
        int n = Math.max(1, Math.min(8, (int) Math.ceil(seg / spacing)));
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n, t2 = t * t, t3 = t2 * t;
            double[] q = new double[3];
            for (int k = 0; k < 3; k++) {
                q[k] = 0.5 * ((2 * p[1][k]) + (-p[0][k] + p[2][k]) * t
                        + (2 * p[0][k] - 5 * p[1][k] + 4 * p[2][k] - p[3][k]) * t2
                        + (-p[0][k] + 3 * p[1][k] - 3 * p[2][k] + p[3][k]) * t3);
            }
            TextureAtlasSprite[] fr = new TextureAtlasSprite[4];
            for (int j = 0; j < 4; j++) fr[j] = Sprites.get("trail_puff_" + j);
            mc.particleEngine.add(new AmbientParticle(mc.level, q[0], q[1], q[2], fr,
                    AmbientParticle.Anim.ONCE, false, 0.2f, 0.85f, LIFE, 0, 0, 0, 0, 1, 14));
        }
    }

    private static void shift(double[][] a) {
        System.arraycopy(a[1], 0, a[0], 0, 3);
        System.arraycopy(a[2], 0, a[1], 0, 3);
        System.arraycopy(a[3], 0, a[2], 0, 3);
    }

    private static void set(double[] a, double x, double y, double z) { a[0] = x; a[1] = y; a[2] = z; }

    private static double dist(double[] a, double[] b) {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
