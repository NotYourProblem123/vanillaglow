package com.example.vanillaglow.sky;

import com.example.vanillaglow.VGConfig;
import com.example.vanillaglow.VanillaGlowClient;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalDouble;

/**
 * Lapisan langit statis lewat jalur render sendiri (bukan partikel).
 * Aurora dan pelangi dibuat sebagai mesh yang menempel pada koordinat dunia (seperti bintang):
 * tidak ikut posisi pemain, tidak ada parallax. Digambar di dalam pass langit vanilla memakai
 * pipeline CELESTIAL (posisi + tekstur, blend alpha) dan buffer vertex sendiri.
 *
 * Alur per frame:  prepare() (sebelum pass dibuka) -> tulis mesh ke GpuBuffer
 *                  draw()    (di akhir renderSunMoonAndStars) -> gambar ke pass yang sama.
 */
public final class SkyLayer {
    private SkyLayer() {}

    private static final int AURORA_SEG = 64, RB_SEG = 96, MW_SEG = 72, CIRRUS_SEG = 96;
    private static final double R = 100.0;
    private static final long T0 = System.nanoTime();

    private static boolean failed;
    private static boolean ready;
    private static int vsize = 20;                      // POSITION_TEX = 3 float + 2 float
    private static GpuBuffer auroraBuf, rainbowBuf, milkyWayBuf, cirrusBuf;
    private static GpuSampler sampler;
    private static ByteBuffer scratch, scrAurora, scrRainbow, scrMilkyWay, scrCirrus;   // dua buffer terpisah: data aurora tidak tertimpa pelangi
    private static int auroraQuads, rbQuads1, rbQuads2, milkyWayQuads, cirrusQuads;
    private static float auroraAlpha, rbAlpha, milkyWayAlpha, cirrusAlpha;
    private static float hue;

    private static final Identifier AURORA_TEX = Identifier.fromNamespaceAndPath("vanillaglow", "textures/environment/aurora_sky.png");
    private static final Identifier RAINBOW_TEX = Identifier.fromNamespaceAndPath("vanillaglow", "textures/environment/rainbow_sky.png");
    private static final Identifier MILKY_WAY_TEX = Identifier.fromNamespaceAndPath("vanillaglow", "textures/environment/milky_way.png");
    private static final Identifier CIRRUS_TEX = Identifier.fromNamespaceAndPath("vanillaglow", "textures/environment/cirrus_clouds.png");

    /** true kalau jalur pipeline dipakai (maka versi partikel dimatikan). */
    public static boolean active(VGConfig cfg) { return cfg.skyPipeline && !failed; }

    private static void init() {
        if (ready || failed) return;
        try {
            vsize = DefaultVertexFormat.POSITION_TEX.getVertexSize();
            var dev = RenderSystem.getDevice();
            int usage = GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST;
            auroraBuf = dev.createBuffer(() -> "vanillaglow aurora", usage, (long) AURORA_SEG * 8 * vsize);
            rainbowBuf = dev.createBuffer(() -> "vanillaglow rainbow", usage, (long) RB_SEG * 16 * vsize);
            milkyWayBuf = dev.createBuffer(() -> "vanillaglow milky way", usage, (long) MW_SEG * 8 * vsize);
            cirrusBuf = dev.createBuffer(() -> "vanillaglow cirrus cloud layers", usage, (long) CIRRUS_SEG * 3 * 8 * vsize);
            sampler = dev.createSampler(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
            scrAurora = ByteBuffer.allocateDirect(AURORA_SEG * 8 * vsize).order(ByteOrder.nativeOrder());
            scrRainbow = ByteBuffer.allocateDirect(RB_SEG * 16 * vsize).order(ByteOrder.nativeOrder());
            scrMilkyWay = ByteBuffer.allocateDirect(MW_SEG * 8 * vsize).order(ByteOrder.nativeOrder());
            scrCirrus = ByteBuffer.allocateDirect(CIRRUS_SEG * 3 * 8 * vsize).order(ByteOrder.nativeOrder());
            ready = true;
        } catch (Throwable t) {
            failed = true;
            System.err.println("[vanillaglow] sky pipeline gagal diinisialisasi, pakai partikel: " + t);
        }
    }

    // ------------------------------------------------------------------ prepare (sebelum pass dibuka)
    public static void prepare() {
        auroraQuads = rbQuads1 = rbQuads2 = milkyWayQuads = cirrusQuads = 0;
        VGConfig cfg = VGConfig.get();
        if (!cfg.skyPipeline || failed) return;
        var sky = VanillaGlowClient.NIGHT_SKY;
        var rb = VanillaGlowClient.RAINBOW;
        boolean aur = cfg.aurora && sky.auroraIntensity > 0.01f;
        boolean rbw = cfg.rainbow && rb.intensity > 0.01f;
        int time = Math.floorMod(VanillaGlowClient.dayTick, 24000);
        float night = time >= 13000 && time <= 23000 ? 1f : 0f;
        if (time > 11000 && time < 13000) night = (13000-time)/2000f;
        if (time > 23000) night = Math.max(0f, (24000-time)/1000f);
        boolean mw = cfg.milkyWay && night > 0.02f;
        boolean clouds = cfg.clouds && cfg.cirrusClouds && (cfg.cirrusLowLayer || cfg.cirrusMidLayer || cfg.cirrusHighLayer);
        if (!aur && !rbw && !mw && !clouds) return;
        init();
        if (!ready) return;

        try {
            var enc = RenderSystem.getDevice().createCommandEncoder();
            if (aur) {
                auroraAlpha = Math.min(0.95f, sky.auroraIntensity) * 0.9f;
                hue = sky.hueShift;
                scratch = scrAurora;
                auroraQuads = buildAurora(sky.auroraIntensity);
                enc.writeToBuffer(auroraBuf.slice(0L, (long) scratch.limit()), scratch);
            }
            if (clouds) {
                var level = Minecraft.getInstance().level;
                float rain = level == null ? 0f : level.getRainLevel(1.0f);
                cirrusAlpha = Math.min(0.52f, 0.18f + 0.16f * (1f - night) + 0.22f * rain);
                scratch = scrCirrus;
                cirrusQuads = buildCirrusClouds(cfg);
                if (cirrusQuads > 0) enc.writeToBuffer(cirrusBuf.slice(0L, (long) scratch.limit()), scratch);
            }
            if (mw) {
                var level = Minecraft.getInstance().level;
                float rain = level == null ? 0f : level.getRainLevel(1.0f);
                milkyWayAlpha = night * (1f - Math.min(0.9f, rain)) * 0.88f;
                scratch = scrMilkyWay;
                milkyWayQuads = buildMilkyWay();
                enc.writeToBuffer(milkyWayBuf.slice(0L, (long) scratch.limit()), scratch);
            }
            if (rbw) {
                rbAlpha = rb.intensity;
                scratch = scrRainbow;
                buildRainbow(rb.dirSign);
                enc.writeToBuffer(rainbowBuf.slice(0L, (long) scratch.limit()), scratch);
            }
        } catch (Throwable t) {
            failed = true;
            auroraQuads = rbQuads1 = rbQuads2 = 0;
            System.err.println("[vanillaglow] sky pipeline error saat prepare, pakai partikel: " + t);
        }
    }

    // ------------------------------------------------------------------ draw (di dalam pass langit)
    public static void draw(RenderPass pass, PoseStack pose) {
        if (failed || !ready || (auroraQuads == 0 && rbQuads1 == 0 && milkyWayQuads == 0 && cirrusQuads == 0)) return;
        try {
            Matrix4f mv = new Matrix4f(RenderSystem.getModelViewStack()).mul(pose.last().pose());
            var tm = Minecraft.getInstance().getTextureManager();
            if (cirrusQuads > 0) {
                drawBuf(pass, mv, tm.getTexture(CIRRUS_TEX), cirrusBuf, cirrusQuads * 6, 0,
                        new Vector4f(0.78f, 0.84f, 0.98f, cirrusAlpha));
            }
            if (milkyWayQuads > 0) {
                drawBuf(pass, mv, tm.getTexture(MILKY_WAY_TEX), milkyWayBuf, milkyWayQuads * 6, 0,
                        new Vector4f(1f, 1f, 1f, milkyWayAlpha));
            }
            if (auroraQuads > 0) {
                float a = auroraAlpha;
                drawBuf(pass, mv, tm.getTexture(AURORA_TEX), auroraBuf, auroraQuads * 6, 0,
                        new Vector4f(1f, 1f - 0.12f * hue, 1f, a));
            }
            if (rbQuads1 > 0) {
                AbstractTexture t = tm.getTexture(RAINBOW_TEX);
                drawBuf(pass, mv, t, rainbowBuf, rbQuads1 * 6, 0, new Vector4f(1f, 1f, 1f, 0.55f * rbAlpha));
                if (rbQuads2 > 0)
                    drawBuf(pass, mv, t, rainbowBuf, rbQuads2 * 6, rbQuads1 * 4, new Vector4f(1f, 1f, 1f, 0.2f * rbAlpha));
            }
        } catch (Throwable t) {
            failed = true;
            System.err.println("[vanillaglow] sky pipeline error saat draw, pakai partikel: " + t);
        }
    }

    private static void drawBuf(RenderPass pass, Matrix4f mv, AbstractTexture tex, GpuBuffer buf,
                                int indexCount, int baseVertex, Vector4f modulator) {
        if (tex == null || tex.getTextureView() == null) return;
        var dyn = RenderSystem.getDynamicUniforms().writeTransform(mv, modulator);
        var idx = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.pushDebugGroup(() -> "vanillaglow sky");
        pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.CELESTIAL));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", dyn);
        pass.setUniform("Sampler0", tex.getTextureView(), sampler);
        pass.setVertexBuffer(0, buf.slice());
        pass.setIndexBuffer(idx.getBuffer(indexCount), idx.type());
        pass.drawIndexed(indexCount, 1, 0, baseVertex, 0);
        pass.popDebugGroup();
    }

    // ------------------------------------------------------------------ Cirrus-style high-altitude cloud bands (original procedural mesh)
    private static int buildCirrusClouds(VGConfig cfg) {
        scratch.clear();
        double t = (System.nanoTime() - T0) / 1e9;
        int quads = 0;
        double[][] bands = {{5.0, 12.0}, {15.0, 23.0}, {27.0, 36.0}};
        boolean[] enabled = {cfg.cirrusLowLayer, cfg.cirrusMidLayer, cfg.cirrusHighLayer};
        double[] drift = {0.0018, -0.0011, 0.00055};
        for (int layer = 0; layer < 3; layer++) {
            if (!enabled[layer]) continue;
            double lo = Math.toRadians(bands[layer][0]);
            double hi = Math.toRadians(bands[layer][1]);
            double offset = t * drift[layer];
            for (int i = 0; i < CIRRUS_SEG; i++) {
                double u0 = i / (double) CIRRUS_SEG, u1 = (i + 1) / (double) CIRRUS_SEG;
                double p0 = (u0 * Math.PI * 2.0) + offset;
                double p1 = (u1 * Math.PI * 2.0) + offset;
                double wav0 = Math.toRadians(1.4 * Math.sin(p0 * 5.0 + layer * 2.1) + 0.8 * Math.sin(p0 * 11.0 - t * 0.03));
                double wav1 = Math.toRadians(1.4 * Math.sin(p1 * 5.0 + layer * 2.1) + 0.8 * Math.sin(p1 * 11.0 - t * 0.03));
                double[] a = dir(p0, lo + wav0, R - 2 - layer * 0.12);
                double[] b = dir(p0, hi + wav0, R - 2 - layer * 0.12);
                double[] c = dir(p1, hi + wav1, R - 2 - layer * 0.12);
                double[] d = dir(p1, lo + wav1, R - 2 - layer * 0.12);
                quads += quad(a, u0 * 2.5f, layer / 3f, b, u0 * 2.5f, (layer + 1) / 3f,
                              c, u1 * 2.5f, (layer + 1) / 3f, d, u1 * 2.5f, layer / 3f);
            }
        }
        scratch.flip();
        return quads;
    }

    // ------------------------------------------------------------------ geometri aurora
    private static int buildAurora(float inten) {
        scratch.clear();
        double t = (System.nanoTime() - T0) / 1e9;
        double span = Math.toRadians(150);
        int n = AURORA_SEG;
        double[][] bot = new double[n + 1][3], top = new double[n + 1][3];
        double[] u = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double x01 = i / (double) n;
            double phi = (x01 - 0.5) * span;                                  // 0 = utara (-Z)
            double fold = 7 * Math.sin(3.1 * phi + t * 0.15) + 4 * Math.sin(7.3 * phi - t * 0.10);
            double r = R + fold;
            double ray = 0.5 + 0.5 * Math.sin(5.0 * phi + t * 0.30) * Math.cos(2.0 * phi - t * 0.11);
            double edge = Math.pow(Math.max(0.0, Math.cos((x01 - 0.5) * Math.PI)), 0.8);   // ujung menyempit
            double e0 = Math.toRadians(9 + 2 * Math.sin(2 * phi + t * 0.2));
            double hgt = Math.toRadians((12 + 14 * ray) * (0.6 + 0.4 * inten)) * edge;
            bot[i] = dir(phi, e0, r);
            top[i] = dir(phi, e0 + hgt, r);
            u[i] = phi * 3.0 + t * 0.012;                                      // gulir halus
        }
        int quads = 0;
        for (int i = 0; i < n; i++) {
            quads += quad(bot[i], u[i], 1f, top[i], u[i], 0f, top[i + 1], u[i + 1], 0f, bot[i + 1], u[i + 1], 1f);
        }
        scratch.flip();
        return quads;
    }

    private static double[] dir(double phi, double elev, double r) {
        double ce = Math.cos(elev);
        return new double[]{ r * ce * Math.sin(phi), r * Math.sin(elev), -r * ce * Math.cos(phi) };
    }

    // ------------------------------------------------------------------ geometri Bima Sakti (tekstur orisinal procedural)
    private static int buildMilkyWay() {
        scratch.clear();
        double t = (System.nanoTime() - T0) / 1e9;
        int quads = 0;
        for (int i = 0; i < MW_SEG; i++) {
            double x0 = i / (double) MW_SEG, x1 = (i + 1) / (double) MW_SEG;
            double p0 = (x0 - 0.5) * Math.toRadians(300), p1 = (x1 - 0.5) * Math.toRadians(300);
            double wave0 = Math.toRadians(31 + 7 * Math.sin(p0 * 1.7 + t * 0.004));
            double wave1 = Math.toRadians(31 + 7 * Math.sin(p1 * 1.7 + t * 0.004));
            double half = Math.toRadians(8.5);
            double[] a = dir(p0, wave0 - half, R - 1), b = dir(p0, wave0 + half, R - 1);
            double[] c = dir(p1, wave1 + half, R - 1), d = dir(p1, wave1 - half, R - 1);
            quads += quad(a, x0, 1f, b, x0, 0f, c, x1, 0f, d, x1, 1f);
        }
        scratch.flip();
        return quads;
    }

    // ------------------------------------------------------------------ geometri pelangi
    private static void buildRainbow(int dirSign) {
        scratch.clear();
        // arah tepat berlawanan matahari; sumbu matahari vanilla ada di bidang X-Y
        double th = 2 * Math.PI * Math.floorMod(VanillaGlowClient.dayTick, 24000) / 24000.0;
        double sunElev = Math.toDegrees(Math.asin(Math.sin(th)));
        double eff = Math.toRadians(Math.max(0.0, Math.min(30.0, sunElev)));    // batasi supaya busur selalu cukup tinggi
        double ax = dirSign * Math.cos(eff), ay = -Math.sin(eff), az = 0;
        double ux = 0, uy = 0, uz = 1;                                             // tegak lurus a
        double vx = ay, vy = -ax, vz = 0;
        rbQuads1 = ring(ax, ay, az, ux, uy, uz, vx, vy, vz, 42.0, 39.0, false);
        rbQuads2 = ring(ax, ay, az, ux, uy, uz, vx, vy, vz, 54.0, 50.5, true);
        scratch.flip();
    }

    private static int ring(double ax, double ay, double az, double ux, double uy, double uz,
                            double vx, double vy, double vz, double outerDeg, double innerDeg, boolean reversed) {
        double ro = Math.toRadians(outerDeg), ri = Math.toRadians(innerDeg);
        float vOut = reversed ? 1f : 0f, vIn = reversed ? 0f : 1f;
        int quads = 0;
        for (int j = 0; j < RB_SEG; j++) {
            double b0 = 2 * Math.PI * j / RB_SEG, b1 = 2 * Math.PI * (j + 1) / RB_SEG;
            double[] o0 = pt(ax, ay, az, ux, uy, uz, vx, vy, vz, ro, b0), o1 = pt(ax, ay, az, ux, uy, uz, vx, vy, vz, ro, b1);
            double[] i0 = pt(ax, ay, az, ux, uy, uz, vx, vy, vz, ri, b0), i1 = pt(ax, ay, az, ux, uy, uz, vx, vy, vz, ri, b1);
            if (Math.max(Math.max(o0[1], o1[1]), Math.max(i0[1], i1[1])) <= 0) continue;   // seluruhnya di bawah horizon
            quads += quad(o0, 0f, vOut, o1, 1f, vOut, i1, 1f, vIn, i0, 0f, vIn);
        }
        return quads;
    }

    private static double[] pt(double ax, double ay, double az, double ux, double uy, double uz,
                               double vx, double vy, double vz, double rho, double beta) {
        double c = Math.cos(rho), s = Math.sin(rho), cb = Math.cos(beta), sb = Math.sin(beta);
        return new double[]{
                R * (c * ax + s * (cb * ux + sb * vx)),
                R * (c * ay + s * (cb * uy + sb * vy)),
                R * (c * az + s * (cb * uz + sb * vz))};
    }

    // ------------------------------------------------------------------ tulis quad (dua sisi)
    private static int quad(double[] a, double ua, float va, double[] b, double ub, float vb,
                            double[] c, double uc, float vc, double[] d, double ud, float vd) {
        vert(a, ua, va); vert(b, ub, vb); vert(c, uc, vc); vert(d, ud, vd);
        vert(d, ud, vd); vert(c, uc, vc); vert(b, ub, vb); vert(a, ua, va);   // sisi belakang
        return 2;
    }

    private static void vert(double[] p, double u, float v) {
        scratch.putFloat((float) p[0]).putFloat((float) p[1]).putFloat((float) p[2]).putFloat((float) u).putFloat(v);
    }
}
