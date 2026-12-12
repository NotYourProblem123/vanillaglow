package com.example.exoticenvironment;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Config di .minecraft/config/exoticenvironment.json */
public final class EEConfig {
    /** Naik tiap default berubah supaya config lama dimigrasi. */
    public int configVersion = 2;

    public boolean enabled = true;
    public boolean fish = true;
    public boolean burrowers = true;
    public boolean decor = true;
    public boolean birds = true;

    /** Batas jumlah makhluk hidup bersamaan (kunci optimasi). */
    public int maxFish = 24;
    public int maxBurrowers = 16;
    public int maxDecor = 16;
    public int maxBirds = 12;

    public int spawnRadius = 32;
    public int despawnRadius = 52;
    public float renderDistance = 48f;

    /** Ikan lari kalau player lebih dekat dari ini (blok). */
    public float fishFleeDistance = 6f;
    /** Kepiting dkk masuk pasir kalau player lebih dekat dari ini, muncul lagi kalau lebih jauh dari showDistance. */
    public float burrowHideDistance = 3.5f;
    public float burrowShowDistance = 5.5f;

    /** Rata-rata jeda antar rombongan burung lewat (detik). */
    public int birdIntervalSeconds = 75;
    public float globalScale = 1f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EEConfig instance;

    public static EEConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static EEConfig load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("exoticenvironment.json");
        EEConfig c = new EEConfig();
        try {
            if (Files.exists(p)) {
                EEConfig read = GSON.fromJson(Files.readString(p), EEConfig.class);
                if (read != null) {
                    c = read;
                    if (c.configVersion < 2) { // migrasi default lama (10 / 8 / 8 blok) ke default baru
                        c.maxBurrowers = 16;
                        c.maxBirds = 12;
                        c.burrowShowDistance = 5.5f;
                        c.configVersion = 2;
                    }
                }
            }
            c.clamp();
            Files.writeString(p, GSON.toJson(c));
        } catch (Exception e) {
            c.clamp();
        }
        return c;
    }

    private void clamp() {
        maxFish = Math.max(0, Math.min(maxFish, 80));
        maxBurrowers = Math.max(0, Math.min(maxBurrowers, 40));
        maxDecor = Math.max(0, Math.min(maxDecor, 60));
        maxBirds = Math.max(0, Math.min(maxBirds, 12));
        spawnRadius = Math.max(12, Math.min(spawnRadius, 64));
        despawnRadius = Math.max(spawnRadius + 8, Math.min(despawnRadius, 96));
        renderDistance = Math.max(16f, Math.min(renderDistance, 96f));
        fishFleeDistance = Math.max(2f, Math.min(fishFleeDistance, 16f));
        burrowHideDistance = Math.max(1.5f, Math.min(burrowHideDistance, 12f));
        burrowShowDistance = Math.max(burrowHideDistance + 1.5f, Math.min(burrowShowDistance, 32f));
        birdIntervalSeconds = Math.max(10, Math.min(birdIntervalSeconds, 1800));
        globalScale = Math.max(0.25f, Math.min(globalScale, 3f));
    }
}
