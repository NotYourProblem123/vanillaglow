package com.example.vanillaglow.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Partikel suasana serbaguna: kunang-kunang, debu, kabut tanah, riak hujan. */
public final class AmbientParticle extends SkyParticle {
    public enum Anim { NONE, CYCLE, PULSE, ONCE }

    // Quad rebah di tanah (untuk riak hujan)
    private static final SingleQuadParticle.FacingCameraMode FLAT =
            (q, cam, pt) -> q.rotationX((float) (-Math.PI / 2));

    private final TextureAtlasSprite[] frames;
    private final Anim anim;
    private final boolean flat;
    private final float maxAlpha, phase;
    private final double jitter;
    private final int fadeIn, fadeOut;
    private double vx, vy, vz;
    private double homeX, homeY, homeZ, pull;
    private boolean hasHome, bob;
    private int frameTicks = 6;
    private boolean upright;
    private float spin, growEnd = 1f, baseHalf;
    private double cdx, cdy, cdz;

    /** Quad tegak (hanya berputar di sumbu Y menghadap kamera), cocok untuk berkas cahaya. */
    public AmbientParticle upright() { this.upright = true; return this; }
    /** Putar terus (radian per tick). */
    public AmbientParticle spin(float s) { this.spin = s; return this; }
    /** Ukuran membesar linear sampai x kali ukuran awal di akhir umur. */
    public AmbientParticle growTo(float f) { this.growEnd = f; return this; }
    /** Gerak tetap per tick yang tidak diredam (jatuh, naik). */
    public AmbientParticle drift(double dx, double dy, double dz) { this.cdx = dx; this.cdy = dy; this.cdz = dz; return this; }
    /** Rotasi awal (miring) dalam radian. */
    public AmbientParticle rollInit(float r) { this.roll = r; this.oRoll = r; return this; }
    /** Ganti frame tiap n tick (tanpa gerak naik-turun). */
    public AmbientParticle frameEvery(int n) { this.frameTicks = Math.max(1, n); return this; }

    /** Warna tint (0..1) untuk tekstur putih. */
    public AmbientParticle tint(float r, float g, float b) {
        this.rCol = r; this.gCol = g; this.bCol = b;
        return this;
    }

    /** Tarik pelan-pelan ke titik tertentu (kupu-kupu berputar di sekitar bunga). */
    public AmbientParticle home(double hx, double hy, double hz, double pullStrength) {
        this.homeX = hx; this.homeY = hy; this.homeZ = hz; this.pull = pullStrength; this.hasHome = true;
        return this;
    }

    /** Gerak naik-turun kecil + ganti frame sayap tiap frameTicks tick. */
    public AmbientParticle flutter(int frameTicks) {
        this.bob = true; this.frameTicks = Math.max(1, frameTicks);
        return this;
    }

    public AmbientParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite[] frames,
                           Anim anim, boolean flat, float half, float maxAlpha, int life,
                           double vx, double vy, double vz, double jitter, int fadeIn, int fadeOut) {
        super(level, x, y, z, frames[0]);
        this.frames = frames; this.anim = anim; this.flat = flat;
        this.maxAlpha = maxAlpha; this.jitter = jitter;
        this.fadeIn = Math.max(1, fadeIn); this.fadeOut = Math.max(1, fadeOut);
        this.vx = vx; this.vy = vy; this.vz = vz;
        this.phase = this.random.nextFloat() * 6.2832f;
        this.lifetime = life;
        this.baseHalf = half;
        hardSize(half);
        this.alpha = 0f;
    }

    @Override
    public SingleQuadParticle.FacingCameraMode getFacingCameraMode() {
        return flat ? FLAT : (upright ? SingleQuadParticle.FacingCameraMode.LOOKAT_Y
                                      : SingleQuadParticle.FacingCameraMode.LOOKAT_XYZ);
    }

    @Override
    public void tick() {
        if (++age >= lifetime) { remove(); return; }
        if (hasHome) { vx += (homeX - x) * pull; vy += (homeY - y) * pull; vz += (homeZ - z) * pull; }
        if (bob) vy += Math.sin(age * 0.5 + phase) * 0.003;
        if (jitter > 0) {
            vx = (vx + (random.nextDouble() - 0.5) * jitter) * 0.96;
            vy = (vy + (random.nextDouble() - 0.5) * jitter) * 0.96;
            vz = (vz + (random.nextDouble() - 0.5) * jitter) * 0.96;
        }
        moveTo(x + vx + cdx, y + vy + cdy, z + vz + cdz);
        if (spin != 0f) { this.oRoll = this.roll; this.roll += spin; }
        if (growEnd != 1f) this.quadSize = baseHalf * (1f + (growEnd - 1f) * (age / (float) lifetime));

        int n = frames.length;
        if (n > 1) {
            int i = switch (anim) {
                case CYCLE -> (age / frameTicks) % n;
                case PULSE -> Math.round((0.5f + 0.5f * (float) Math.sin(age * 0.15 + phase)) * (n - 1));
                case ONCE -> Math.min(n - 1, age * n / lifetime);
                default -> 0;
            };
            setSprite(frames[i]);
        }
        float a = maxAlpha;
        if (age < fadeIn) a *= age / (float) fadeIn;
        int rem = lifetime - age;
        if (rem < fadeOut) a *= rem / (float) fadeOut;
        this.alpha = a;
    }
}
