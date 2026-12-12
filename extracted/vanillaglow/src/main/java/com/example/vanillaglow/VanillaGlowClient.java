package com.example.vanillaglow;

import com.example.vanillaglow.fx.AmbientFx;
import com.example.vanillaglow.fx.SkyFx;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;

import java.lang.reflect.Method;

public class VanillaGlowClient implements ClientModInitializer {
    public static final AtmosphereState STATE = new AtmosphereState();
    public static final ParticleBudget BUDGET = new ParticleBudget();
    public static final CrowFlock CROWS = new CrowFlock();
    public static final CritterFlock BATS = new CritterFlock(6, 8, 24, 0.30, 0.48, 0.03, 0.55, 90);
    public static final CritterFlock BIRDS = new CritterFlock(5, 14, 34, 0.22, 0.34, 0.012, 0.5, 120);
    public static final NightSky NIGHT_SKY = new NightSky();
    public static final CloudStyle CLOUDS = new CloudStyle();
    public static final Rainbow RAINBOW = new Rainbow();

    /** Pengali jumlah partikel (diatur penjaga FPS, maksimal = particleScale di config). */
    public static float perf = 0.7f;
    /** Warna horizon (gradien langit) yang meluncur halus; horizonK = kekuatan campur ke warna kabut. */
    private static final float[] horizon = {0.75f, 0.88f, 1f}, horizonTmp = new float[3];
    private static float horizonK;
    /** Tick waktu hari terakhir (dibaca SkyLayer untuk arah pelangi). */
    public static int dayTick = 6000;
    private static int fpsTimer;
    private static KeyMapping settingsKey;

    // ---- Angin untuk hujan miring ----
    private static float windX, windZ, windAngle = 0.6f;
    private static int windTick;
    public static float windX() { return windX; }
    public static float windZ() { return windZ; }

    @Override
    public void onInitializeClient() {
        perf = VGConfig.get().particleScale;
        settingsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.vanillaglow.settings", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O,
                KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settingsKey.consumeClick()) client.setScreen(new VGSettingsScreen(client.screen));
            if (client.level == null || client.player == null) return;
            VGConfig cfg = VGConfig.get();
            var s = WorldSampler.sample(client);
            dayTick = s.dayTick();
            BUDGET.startTick();

            // ---- Penjaga FPS ----
            if (cfg.fpsGuard && ++fpsTimer >= 20) {
                fpsTimer = 0;
                int fps = readFps(client);
                if (fps > 0) {
                    if (fps < cfg.minFps) perf = Math.max(0.25f, perf - 0.1f);
                    else if (fps > cfg.minFps + 20) perf = Math.min(cfg.particleScale, perf + 0.05f);
                }
            }

            // ---- Profil atmosfer: pagi, golden hour, malam, hujan, badai ----
            float night = 1f - s.daylight();
            float wet = s.rain();
            float storm = s.thunder();
            float warm = s.sunset();
            float morning = s.morning() * (1f - wet);
            boolean inWater = client.player.isUnderWater();
            boolean inLava = client.player.isInLava();

            AtmosphereState.Target target;
            if (inLava || !s.overworld() || !cfg.fog) {
                target = new AtmosphereState.Target(1f, 1f, 1f, 1f, 1f, 0f);
            } else if (inWater) {
                // di bawah air: lebih jernih dan sedikit toska
                target = cfg.waterFx ? new AtmosphereState.Target(1f, 1.18f, 0.88f, 1f, 1.03f, 0f)
                                     : new AtmosphereState.Target(1f, 1f, 1f, 1f, 1f, 0f);
            } else {
                float fogS = clamp(0.94f - 0.04f * night - 0.35f * wet - 0.10f * storm - 0.10f * warm - 0.18f * morning, 0.35f, 1f);
                float fogE = clamp(0.92f - 0.05f * night - 0.22f * wet - 0.08f * storm - 0.07f * warm - 0.12f * morning, 0.45f, 1f);
                float tr = 0.98f - 0.08f * wet;
                float tg = 1.00f - 0.05f * wet - 0.03f * warm;
                float tb = clamp(0.98f + 0.02f * night + 0.02f * wet - 0.08f * warm, 0f, 1f);
                target = new AtmosphereState.Target(fogS, fogE, tr, tg, tb, 0.3f + 0.5f * wet);
            }
            STATE.approach(target, 0.015f);

            // ---- Gradien horizon: warna kabut/langit dekat cakrawala mengikuti waktu hari ----
            com.example.vanillaglow.sky.SkyPalette.ensure(cfg);
            boolean grad = cfg.skyGradient && cfg.fog && s.overworld() && !inWater && !inLava;
            com.example.vanillaglow.sky.SkyPalette.color(s.dayTick(), com.example.vanillaglow.sky.SkyPalette.HORIZON, horizonTmp);
            for (int i = 0; i < 3; i++) horizon[i] += (horizonTmp[i] - horizon[i]) * 0.03f;
            float kTarget = grad ? cfg.skyGradientStrength * (1f - 0.7f * wet) : 0f;   // hujan memudarkan gradien
            horizonK += (kTarget - horizonK) * 0.03f;

            // ---- Angin (hujan miring) ----
            windTick++;
            windAngle += 0.0004f;
            float gust = 0.5f + 0.5f * (float) Math.sin(windTick * 0.01 + Math.sin(windTick * 0.003) * 2.0);
            float strength = 0.10f + 0.06f * gust + 0.16f * storm;
            windX += ((float) Math.cos(windAngle) * strength - windX) * 0.02f;
            windZ += ((float) Math.sin(windAngle) * strength - windZ) * 0.02f;

            // ---- Logika efek ----
            double px = client.player.getX(), py = client.player.getY(), pz = client.player.getZ();
            var ee = com.example.exoticenvironment.EEConfig.get();
            boolean exoBirds = cfg.exoticEnvironment && ee.enabled && ee.birds;   // burung 3D menggantikan sprite
            if (cfg.crows && !exoBirds) CROWS.tick(px, py, pz, s.daylight(), s.rain(), s.canSeeSky()); else CROWS.crows().clear();
            boolean surface = py > 50;
            BATS.tick(px, py, pz, cfg.bats && s.overworld() && surface && s.rain() < 0.3f
                    && s.dayTick() >= 11500 && s.dayTick() <= 14500, perf);
            BIRDS.tick(px, py, pz, cfg.birds && !exoBirds && s.overworld() && surface && s.rain() < 0.15f
                    && s.dayTick() <= 5500, perf);
            NIGHT_SKY.tick(1f - s.daylight(), s.rain(), s.canSeeSky() && (cfg.aurora || cfg.shootingStars), s.coldBias());
            if (cfg.rainbow && s.overworld()) RAINBOW.tick(s.daylight(), s.rain(), s.dayTick()); else RAINBOW.intensity = 0f;
            CLOUDS.update(s.daylight(), s.sunset(), s.rain());
            if (cfg.cloudCustomColors) { com.example.vanillaglow.sky.SkyPalette.ensure(cfg); CLOUDS.applyPalette(s.dayTick(), s.rain()); }
            CLOUDS.tickFlash(cfg.stormCloudFlash && s.overworld() ? storm : 0f);

            // ---- Partikel ----
            SkyFx.tick(client, cfg);
            AmbientFx.tick(client, s, cfg, perf);
            com.example.vanillaglow.fx.ButterflyFx.tick(client, s, cfg, perf);
            com.example.vanillaglow.fx.TrailFx.tick(client, cfg, perf);
            com.example.vanillaglow.fx.BowFx.tick(client, cfg, perf);
            com.example.vanillaglow.fx.ItemFx.tick(client, cfg, perf);
            com.example.vanillaglow.fx.WorldFx.tick(client, s, cfg, perf);
            com.example.vanillaglow.fx.LightFx.tick(client, cfg, perf);
            com.example.vanillaglow.fx.WaterFx.tick(client, s, cfg, perf);
            com.example.vanillaglow.fx.BlockFx.tick(client, s, cfg, perf);
            com.example.vanillaglow.fx.GlassFx.tick(client, s, cfg, perf);
        });
    }

    // ---- Fog (dipanggil dari FogRendererMixin sebelum data fog dikirim ke GPU) ----
    private static FogData lastFog;
    private static float lastStart, lastEnd;

    public static void applyFog(FogData d) {
        if (!VGConfig.get().fog) return;
        if (d == lastFog && d.environmentalStart == lastStart && d.environmentalEnd == lastEnd) return;
        if (d.environmentalStart > 0f) d.environmentalStart *= STATE.fogStart;
        d.environmentalEnd *= STATE.fogEnd;
        d.color.mul(STATE.r, STATE.g, STATE.b, 1f);
        if (horizonK > 0.001f) {
            var c = d.color;
            c.set(c.x() + (horizon[0] - c.x()) * horizonK, c.y() + (horizon[1] - c.y()) * horizonK,
                  c.z() + (horizon[2] - c.z()) * horizonK, c.w());
        }
        lastFog = d;
        lastStart = d.environmentalStart;
        lastEnd = d.environmentalEnd;
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    // FPS dibaca lewat refleksi supaya tidak error compile kalau nama method beda; -1 = tidak tersedia.
    private static Method fpsMethod;
    private static boolean fpsLooked;

    private static int readFps(Minecraft mc) {
        try {
            if (!fpsLooked) { fpsLooked = true; try { fpsMethod = Minecraft.class.getMethod("getFps"); } catch (Throwable ignored) {} }
            if (fpsMethod == null) return -1;
            return ((Number) fpsMethod.invoke(mc)).intValue();
        } catch (Throwable t) {
            return -1;
        }
    }
}
