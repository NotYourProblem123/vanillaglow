package com.example.exoticenvironment.critter;

import com.example.exoticenvironment.model.Anim;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/** Satu makhluk client-side (bukan Entity, jadi tidak ada desync server). */
public final class Critter {
    public static final int WANDER = 0, FLEE = 1, HIDING = 2, HIDDEN = 3, EMERGING = 4, FLY = 5;
    /** Pola terbang burung. */
    public static final int PAT_LINE = 0, PAT_CIRCLE = 1, PAT_APPROACH = 2;

    public final Species sp;
    public final Identifier texture;

    public double x, y, z, ox, oy, oz;
    public float yaw, oyaw, pitch, opitch;
    public float burrow, oburrow;
    public int state = WANDER;
    public int light = LightCoordsUtil.FULL_BRIGHT;
    public boolean dead;

    // AI
    double vx, vz;
    float vy, targetVy, targetYaw, speed;
    int age, turnTimer, stateTicks, pauseTicks, lightTimer, maxAge, groundY;
    boolean moving;
    double baseY;
    float phase;
    int hiddenTicks;

    // burung
    int pattern;
    double bx, bz, cx, cz, perpX, perpZ;
    float radius, angle, angVel, weaveAmp, weaveFreq;
    int circleTicks;

    // animasi
    Anim.Bound[] clips, prevClips;
    float time, prevTime, animSpeed = 1f, blend = 1f;
    public final float[] pose, poseB;

    public Critter(Species sp, int variant) {
        this.sp = sp;
        this.texture = sp.textures[variant % sp.textures.length];
        int n = sp.model.boneCount() * 9;
        this.pose = new float[n];
        this.poseB = new float[n];
        this.clips = sp.idle != null ? sp.idle : sp.move;
    }

    public void setPos(double x, double y, double z) {
        this.x = this.ox = x;
        this.y = this.oy = y;
        this.z = this.oz = z;
    }

    void savePrev() {
        ox = x;
        oy = y;
        oz = z;
        oyaw = yaw;
        opitch = pitch;
        oburrow = burrow;
    }

    void setAnim(Anim.Bound[] next, float speed) {
        animSpeed = speed;
        if (next == null || next == clips) return;
        prevClips = clips;
        prevTime = time;
        clips = next;
        time = 0f;
        blend = prevClips == null ? 1f : 0f;
    }

    void tickAnim() {
        time += 0.05f * animSpeed;
        prevTime += 0.05f;
        if (blend < 1f) blend = Math.min(1f, blend + 0.12f);
    }

    /** Hitung pose untuk frame render (partial = 0..1). */
    public void samplePose(float partial) {
        sp.model.resetPose(pose);
        float t = time + partial * 0.05f * animSpeed;
        for (Anim.Bound b : clips) b.apply(t, pose);
        if (blend < 1f && prevClips != null) {
            sp.model.resetPose(poseB);
            float pt = prevTime + partial * 0.05f;
            for (Anim.Bound b : prevClips) b.apply(pt, poseB);
            float w = Math.min(1f, blend + partial * 0.12f);
            for (int i = 0; i < pose.length; i++) pose[i] = poseB[i] + (pose[i] - poseB[i]) * w;
        }
    }
}
