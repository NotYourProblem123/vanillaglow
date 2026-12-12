package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Method;
import java.util.Random;

/**
 * Efek busur DAN crossbow: cincin kecil->besar mengikuti charge, percikan saat penuh,
 * dan ledakan (gelombang cincin + percikan + garis kilat) saat dilepas.
 * Busur = biru, crossbow = emas.
 */
public final class BowFx {
    private BowFx() {}

    /** Keadaan yang dibaca BowRingParticle. */
    static final class State { boolean active, xbow, idle; float prog; }
    static final State S = new State();

    private static final Random RNG = new Random();
    private static BowRingParticle ring;
    private static boolean wasBow, wasLoaded, wasXCharge, fallbackLoaded, prevUseDown;
    private static int lastBowTicks;
    private static float lastXProg;
    private static Object lastLevel;

    /** Titik di depan-kanan pemain, dekat posisi busur. */
    static double[] anchor(net.minecraft.client.player.LocalPlayer p) {
        var eye = p.getEyePosition();
        var look = p.getLookAngle();
        double yaw = Math.toRadians(p.getYRot());
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        return new double[]{ eye.x + look.x * 1.2 + rx * 0.45, eye.y + look.y * 1.2 - 0.25, eye.z + look.z * 1.2 + rz * 0.45 };
    }

    public static void tick(Minecraft mc, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null || !cfg.bowFx) { S.active = false; return; }
        if (lastLevel != level) { ring = null; wasBow = wasLoaded = wasXCharge = fallbackLoaded = false; lastLevel = level; }

        boolean using = p.isUsingItem();
        ItemStack use = p.getUseItem();
        boolean bow = using && use.is(Items.BOW);
        boolean xCharge = using && use.is(Items.CROSSBOW);
        ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
        ItemStack cb = main.is(Items.CROSSBOW) ? main : (off.is(Items.CROSSBOW) ? off : null);

        // --- progres charge ---
        int ticks = using ? p.getTicksUsingItem() : 0;
        float prog = 0f;
        if (bow) {
            prog = Math.min(1f, ticks / 20f);
        } else if (xCharge) {
            int total = ticks + p.getUseItemRemainingTicks();
            int dur = (total > 2000 || total < 8) ? 25 : total - 3;   // durasi charge crossbow (Quick Charge ikut)
            prog = Math.min(1f, ticks / (float) dur);
            lastXProg = prog;
        }
        if (wasXCharge && !xCharge && lastXProg >= 0.95f) fallbackLoaded = true;   // selesai charge = terisi
        wasXCharge = xCharge;

        // --- crossbow terisi / ditembakkan ---
        boolean useDown = mc.options.keyUse.isDown();
        boolean loaded = false, fired = false;
        if (cb == null) {
            fallbackLoaded = false;
        } else if (!using) {
            Boolean r = isCharged(cb);                      // baca status asli lewat refleksi kalau tersedia
            if (r != null) {
                loaded = r;
                fired = wasLoaded && !loaded;
            } else {                                        // cadangan: tebak dari tombol klik kanan
                loaded = fallbackLoaded;
                if (loaded && useDown && !prevUseDown) { fired = true; fallbackLoaded = false; loaded = false; }
            }
        }
        prevUseDown = useDown;

        // --- keadaan untuk cincin ---
        S.xbow = xCharge || (loaded && !bow);
        S.active = bow || xCharge || loaded;
        S.idle = loaded && !bow && !xCharge;
        S.prog = S.idle ? 1f : prog;

        if (S.active && (ring == null || !ring.isAlive())) {
            ring = new BowRingParticle(level, Sprites.get(S.xbow ? "xbow_ring" : "bow_ring"));
            mc.particleEngine.add(ring);
        }
        // percikan saat charge penuh
        if ((bow || xCharge) && prog >= 1f && p.tickCount % 3 == 0) spark(mc, anchor(p), S.xbow, 0.02);

        // --- lepas: busur ---
        if (wasBow && !bow && lastBowTicks >= 10) burst(mc, p, Math.min(1f, lastBowTicks / 20f), false, perf);
        // --- lepas: crossbow ---
        if (fired) burst(mc, p, 1f, true, perf);

        wasBow = bow;
        wasLoaded = loaded;
        if (bow) lastBowTicks = ticks;
    }

    /** Ledakan saat dilepas: gelombang cincin, percikan menyebar, dan garis kilat ke depan. */
    private static void burst(Minecraft mc, net.minecraft.client.player.LocalPlayer p, float prog, boolean xbow, float perf) {
        double[] a = anchor(p);
        var look = p.getLookAngle();
        String pre = xbow ? "xbow" : "bow";
        float scale = 0.55f + 0.65f * prog;

        // 1) gelombang cincin melaju searah bidikan
        mc.particleEngine.add(new RingBurstParticle(mc.level, Sprites.get(pre + "_ring"), a[0], a[1], a[2],
                look.x, look.y, look.z, (float) Math.toRadians(p.getYRot()), (float) Math.toRadians(p.getXRot()), scale));

        // 2) percikan menyebar dalam kerucut ke depan
        int n = Math.max(3, Math.round((6 + 10 * prog) * perf));
        for (int i = 0; i < n; i++) {
            double sp = 0.18 + 0.22 * prog * RNG.nextDouble();
            double vx = look.x + (RNG.nextDouble() - 0.5) * 0.7;
            double vy = look.y + (RNG.nextDouble() - 0.5) * 0.7;
            double vz = look.z + (RNG.nextDouble() - 0.5) * 0.7;
            sparkVel(mc, a[0], a[1], a[2], vx * sp, vy * sp, vz * sp, pre, 18);
        }
        // 3) garis kilat lurus di sepanjang arah bidikan
        int line = Math.max(3, Math.round(7 * perf));
        for (int i = 0; i < line; i++) {
            double d = 0.6 + i * 0.7;
            sparkVel(mc, a[0] + look.x * d, a[1] + look.y * d, a[2] + look.z * d,
                    look.x * 0.12, look.y * 0.12, look.z * 0.12, pre, 12);
        }
    }

    private static void spark(Minecraft mc, double[] a, boolean xbow, double speed) {
        double ang = RNG.nextDouble() * Math.PI * 2, up = RNG.nextDouble() - 0.5;
        sparkVel(mc, a[0] + (RNG.nextDouble() - 0.5) * 0.4, a[1] + (RNG.nextDouble() - 0.5) * 0.4,
                a[2] + (RNG.nextDouble() - 0.5) * 0.4,
                Math.cos(ang) * speed, up * speed, Math.sin(ang) * speed, xbow ? "xbow" : "bow", 16);
    }

    private static void sparkVel(Minecraft mc, double x, double y, double z, double vx, double vy, double vz, String pre, int life) {
        TextureAtlasSprite[] f = new TextureAtlasSprite[4];
        for (int i = 0; i < 4; i++) f[i] = Sprites.get(pre + "_spark_" + i);
        mc.particleEngine.add(new AmbientParticle(mc.level, x, y, z, f, AmbientParticle.Anim.CYCLE, false,
                0.07f, 0.95f, life, vx, vy, vz, 0.01, 1, 8));
    }

    // CrossbowItem.isCharged(ItemStack) lewat refleksi: null kalau method tidak ada di versi ini.
    private static Method chargedMethod;
    private static boolean chargedLooked;

    private static Boolean isCharged(ItemStack stack) {
        try {
            if (!chargedLooked) {
                chargedLooked = true;
                try { chargedMethod = CrossbowItem.class.getMethod("isCharged", ItemStack.class); } catch (Throwable ignored) {}
            }
            if (chargedMethod == null) return null;
            return (Boolean) chargedMethod.invoke(null, stack);
        } catch (Throwable t) {
            return null;
        }
    }
}
