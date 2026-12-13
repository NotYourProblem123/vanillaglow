package com.example.exoticenvironment.critter;

import com.example.exoticenvironment.EEConfig;
import com.example.exoticenvironment.model.GeoModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Mengirim geometri makhluk ke renderer lewat COLLECT_SUBMITS, dengan culling jarak + arah pandang. */
public final class CritterRenderer {
    private static final Matrix4f BASE = new Matrix4f();

    private CritterRenderer() {}

    public static void render(LevelRenderContext ctx) {
        if (CritterManager.CRITTERS.isEmpty()) return;
        EEConfig cfg = EEConfig.get();
        Minecraft mc = Minecraft.getInstance();
        if (!cfg.enabled || mc.player == null || !com.example.vanillaglow.VGConfig.get().exoticEnvironment) return;

        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        double yawL = Math.toRadians(mc.player.getYRot()), pitchL = Math.toRadians(mc.player.getXRot());
        double lookX = -Math.sin(yawL) * Math.cos(pitchL), lookY = -Math.sin(pitchL), lookZ = Math.cos(yawL) * Math.cos(pitchL);
        if (mc.options.getCameraType().isMirrored()) { lookX = -lookX; lookY = -lookY; lookZ = -lookZ; }   // F5 depan
        var collector = ctx.submitNodeCollector();
        PoseStack ps = ctx.poseStack();

        for (Critter c : CritterManager.CRITTERS) {
            Species s = c.sp;
            float burrow = Mth.lerp(pt, c.oburrow, c.burrow);
            if (burrow >= 0.98f) continue; // sudah masuk pasir sepenuhnya

            double dx = Mth.lerp(pt, c.ox, c.x) - cam.x;
            double dy = Mth.lerp(pt, c.oy, c.y) - cam.y;
            double dz = Mth.lerp(pt, c.oz, c.z) - cam.z;
            double d2 = dx * dx + dy * dy + dz * dz;
            float rd = s.renderDistance > 0f ? s.renderDistance : cfg.renderDistance;
            if (d2 > (double) rd * rd) continue;

            double dist = Math.sqrt(d2);
            double dot = dx * lookX + dy * lookY + dz * lookZ;
            if (dot < 0.25 * dist - (4.0 + 2.0 * s.scale)) continue; // di luar sudut pandang

            c.samplePose(pt);

            final float scale = s.scale * cfg.globalScale;
            final float sink = burrow * 0.45f * scale;
            final float squish = 1f - burrow * 0.35f;
            final float yawRad = (float) Math.toRadians(c.oyaw + Mth.wrapDegrees(c.yaw - c.oyaw) * pt);
            final float pitchRad = (float) Math.toRadians(Mth.lerp(pt, c.opitch, c.pitch));
            final int light = c.light;
            final float[] pose = c.pose;
            final GeoModel model = s.model;

            ps.pushPose();
            ps.translate(dx, dy, dz);
            collector.submitCustomGeometry(ps, RenderTypes.entityCutout(c.texture), (p, buf) -> {
                BASE.set(p.pose());
                if (sink != 0f) BASE.translate(0f, -sink, 0f);
                BASE.rotateY((float) Math.PI - yawRad);
                if (pitchRad != 0f) BASE.rotateX(-pitchRad);
                BASE.scale(scale, scale * squish, scale);
                model.render(BASE, buf, pose, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            });
            ps.popPose();
        }
    }
}
