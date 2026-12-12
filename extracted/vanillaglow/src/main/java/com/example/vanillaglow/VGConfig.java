package com.example.vanillaglow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Config di .minecraft/config/vanillaglow.json. preset: low | medium | high | custom. */
public final class VGConfig {
    public String preset = "medium";
    public boolean fog = true, clouds = true, rainSlant = true, stormCloudFlash = true;
    /** WeatherGlass client-side surface particle controls; not a screen-space glass shader. */
    public boolean glassRain = true, glassSnow = true, glassFrost = true, glassDust = true, glassBreath = true;
    public boolean glassCondensation = true, glassDrips = true;
    /** 0.1..1.5 visual density multiplier for glass effects. */
    public float glassEffectIntensity = 0.7f;
    public boolean aurora = true, shootingStars = true, rainbow = true;
    /** Cirrus-inspired procedural cloud bands and Milky Way sky overlay. */
    public boolean cirrusClouds = true, cirrusLowLayer = true, cirrusMidLayer = true, cirrusHighLayer = true, milkyWay = true;
    public boolean crows = true, bats = true, birds = true;
    public boolean fireflies = true, dust = true, mist = true, ripples = true;
    public boolean elytraTrail = true, bowFx = true, butterflies = true;
    /** Efek item jatuh: cincin + berkas cahaya sesuai rarity. Rarity minimum: common | uncommon | rare | epic. */
    public boolean itemFx = true;
    /** Makhluk 3D (ikan, kepiting, burung) dari Exotic Environment. Detailnya di config/exoticenvironment.json. */
    public boolean exoticEnvironment = true;
    /** Dunia, cahaya, dan air. */
    public boolean leaves = true, pollen = true, snowSparkle = true, netherAsh = true, lightningRing = true;
    /** Aurora dan pelangi lewat jalur render sendiri (statis di langit). Matikan untuk kembali ke partikel. */
    public boolean skyPipeline = true;
    /** Efek blok: asap obor/lilin, tungku, bara + uap lava, debu redstone/glowstone. */
    public boolean blockFx = true, torchSmoke = true, furnaceFx = true, lavaFx = true, blockDust = true;
    /** Gradien warna horizon langit/kabut per waktu (pagi, siang, sore, malam). Format warna: "#RRGGBB". */
    public boolean skyGradient = true;
    /** 0..1 : seberapa kuat warna horizon dicampur ke warna kabut/langit. */
    public float skyGradientStrength = 0.35f;
    public String horizonMorning = "#FFB48C", horizonDay = "#BFE0FF", horizonEvening = "#FF9468", horizonNight = "#1A2150";
    /** Warna awan buatan sendiri per waktu. Kalau false, pakai palet bawaan CloudStyle. */
    public boolean cloudCustomColors = false;
    public String cloudMorning = "#FFE3D2", cloudDay = "#F4F8FF", cloudEvening = "#FFC2B0", cloudNight = "#5C6399";
    /** 0..1 : keburaman/transparansi awan per waktu (1 = penuh). */
    public float cloudFadeMorning = 0.92f, cloudFadeDay = 1f, cloudFadeEvening = 0.85f, cloudFadeNight = 0.8f;
    public boolean godRays = true, lightGlow = true, starTwinkle = true, skyHalo = true, waterFx = true;
    /** Client-only ocean visuals: particles only; never changes fluid blocks or entity physics. */
    public boolean oceanFoam = true, oceanSunGlitter = true, oceanCaustics = true, oceanPlankton = true, oceanStormSpray = true, oceanWaveCrests = true;
    /** Restored underwater ambience modules. */
    public boolean oceanBubbles = true, oceanDeepSilt = true;
    /** 0.25..1.5 ocean visual density multiplier. */
    public float oceanIntensity = 0.85f;
    /** Rustling Leaves-inspired visuals only: no leaf litter blocks, raking, networking, or world edits. */
    public boolean leafGusts = true, leafWhirlwinds = true, autumnLeafColors = true;
    /** 0.25..1.5 visual intensity multiplier for ocean particles. */
    public String itemFxMinRarity = "common";
    /** 0.25 .. 1.0 : pengali jumlah partikel suasana. */
    public float particleScale = 0.7f;
    /** Penjaga FPS: kalau FPS di bawah minFps, jumlah partikel dikurangi otomatis. */
    public boolean fpsGuard = true;
    public int minFps = 40;

    private static VGConfig instance;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static VGConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    public static void save() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("vanillaglow.json");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(get()));
        } catch (Exception e) {
            System.err.println("[vanillaglow] gagal menyimpan config: " + e);
        }
    }

    private static VGConfig load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("vanillaglow.json");
        VGConfig c = new VGConfig();
        try {
            if (Files.exists(file)) {
                VGConfig r = GSON.fromJson(Files.readString(file), VGConfig.class);
                if (r != null) c = r;
            } else {
                Files.writeString(file, GSON.toJson(c));
            }
        } catch (Exception e) {
            System.err.println("[vanillaglow] gagal baca config, pakai default: " + e);
        }
        c.applyPreset();
        return c;
    }

    private void applyPreset() {
        if (preset == null) preset = "medium";
        switch (preset.toLowerCase()) {
            case "low" -> {
                crows = bats = birds = false; dust = mist = ripples = false;
                itemFxMinRarity = "uncommon"; blockFx = false; godRays = false; waterFx = false; exoticEnvironment = false;
                fireflies = true; butterflies = false; elytraTrail = bowFx = true;
                aurora = shootingStars = rainbow = true; particleScale = 0.4f;
            }
            case "medium" -> {
                crows = bats = birds = fireflies = dust = mist = ripples = true;
                butterflies = elytraTrail = bowFx = exoticEnvironment = true;
                aurora = shootingStars = rainbow = true; particleScale = 0.7f;
            }
            case "high" -> {
                crows = bats = birds = fireflies = dust = mist = ripples = true;
                butterflies = elytraTrail = bowFx = exoticEnvironment = true;
                aurora = shootingStars = rainbow = true; particleScale = 1.0f;
            }
            default -> { /* custom: pakai nilai di file */ }
        }
        particleScale = Math.max(0.25f, Math.min(1f, particleScale));
        skyGradientStrength = Math.max(0f, Math.min(1f, skyGradientStrength));
    }
}
