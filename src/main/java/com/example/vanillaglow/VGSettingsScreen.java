package com.example.vanillaglow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Menu konfigurasi VanillaGlow. Semua perubahan disimpan ke config/vanillaglow.json. */
public final class VGSettingsScreen extends Screen {
    private final Screen parent;
    private int page = 0;
    private int sub = 0;   // halaman di dalam tab
    private final List<Runnable> refreshers = new ArrayList<>();
    private static final String[] PAGES = {"Sky", "Weather", "Ocean", "Nature", "World", "Performance"};

    public VGSettingsScreen(Screen parent) {
        super(Component.literal("VanillaGlow Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        refreshers.clear();
        int tabWidth = Math.min(92, (this.width - 24) / PAGES.length);
        for (int i = 0; i < PAGES.length; i++) {
            final int selected = i;
            addRenderableWidget(Button.builder(Component.literal(PAGES[i]), b -> {
                page = selected;
                sub = 0;
                rebuildWidgets();
            }).bounds(12 + i * tabWidth, 34, tabWidth - 3, 20).build());
        }
        VGConfig c = VGConfig.get();
        List<Entry> entries = switch (page) {
            case 0 -> List.of(
                e("Fog / atmospheric fog", () -> c.fog, v -> c.fog = v),
                e("Cloud color & tint", () -> c.clouds, v -> c.clouds = v),
                e("Cirrus cloud engine", () -> c.cirrusClouds, v -> c.cirrusClouds = v),
                e("Cirrus low cloud layer", () -> c.cirrusLowLayer, v -> c.cirrusLowLayer = v),
                e("Cirrus middle cloud layer", () -> c.cirrusMidLayer, v -> c.cirrusMidLayer = v),
                e("Cirrus high cloud layer", () -> c.cirrusHighLayer, v -> c.cirrusHighLayer = v),
                e("Milky Way night sky", () -> c.milkyWay, v -> c.milkyWay = v),
                e("Sky gradient", () -> c.skyGradient, v -> c.skyGradient = v),
                e("Aurora", () -> c.aurora, v -> c.aurora = v),
                e("Shooting stars", () -> c.shootingStars, v -> c.shootingStars = v),
                e("Rainbow", () -> c.rainbow, v -> c.rainbow = v),
                e("God rays", () -> c.godRays, v -> c.godRays = v),
                e("Star twinkle", () -> c.starTwinkle, v -> c.starTwinkle = v),
                e("Sky halo", () -> c.skyHalo, v -> c.skyHalo = v),
                e("Storm cloud flash", () -> c.stormCloudFlash, v -> c.stormCloudFlash = v));
            case 1 -> List.of(
                e("Slanted rain / wind", () -> c.rainSlant, v -> c.rainSlant = v),
                e("Water effects", () -> c.waterFx, v -> c.waterFx = v),
                e("Water ripples", () -> c.ripples, v -> c.ripples = v),
                e("Mist", () -> c.mist, v -> c.mist = v),
                e("Dust particles", () -> c.dust, v -> c.dust = v),
                e("Snow sparkle", () -> c.snowSparkle, v -> c.snowSparkle = v),
                e("Nether ash", () -> c.netherAsh, v -> c.netherAsh = v),
                e("Glass rain (experimental)", () -> c.glassRain, v -> c.glassRain = v),
                e("Glass snow (experimental)", () -> c.glassSnow, v -> c.glassSnow = v),
                e("Glass frost (experimental)", () -> c.glassFrost, v -> c.glassFrost = v),
                e("Glass dust (experimental)", () -> c.glassDust, v -> c.glassDust = v),
                e("Glass breath", () -> c.glassBreath, v -> c.glassBreath = v),
                e("Glass condensation", () -> c.glassCondensation, v -> c.glassCondensation = v),
                e("Glass water drips", () -> c.glassDrips, v -> c.glassDrips = v));
            case 2 -> List.of(
                e("Ocean visuals master", () -> c.waterFx, v -> c.waterFx = v),
                e("Shore foam", () -> c.oceanFoam, v -> c.oceanFoam = v),
                e("Sun / moon glitter", () -> c.oceanSunGlitter, v -> c.oceanSunGlitter = v),
                e("Underwater caustics", () -> c.oceanCaustics, v -> c.oceanCaustics = v),
                e("Underwater plankton", () -> c.oceanPlankton, v -> c.oceanPlankton = v),
                e("Storm spray particles", () -> c.oceanStormSpray, v -> c.oceanStormSpray = v),
                e("Wave crest glints", () -> c.oceanWaveCrests, v -> c.oceanWaveCrests = v),
                e("Underwater bubbles", () -> c.oceanBubbles, v -> c.oceanBubbles = v),
                e("Deep ocean silt", () -> c.oceanDeepSilt, v -> c.oceanDeepSilt = v),
                e("Ocean intensity: high", () -> c.oceanIntensity > 0.8f, v -> c.oceanIntensity = v ? 1.15f : 0.35f));
            case 3 -> List.of(
                e("Birds", () -> c.birds, v -> c.birds = v),
                e("Crows", () -> c.crows, v -> c.crows = v),
                e("Bats", () -> c.bats, v -> c.bats = v),
                e("Fireflies", () -> c.fireflies, v -> c.fireflies = v),
                e("Butterflies", () -> c.butterflies, v -> c.butterflies = v),
                e("Exotic creatures", () -> c.exoticEnvironment, v -> c.exoticEnvironment = v),
                e("Falling leaf visuals", () -> c.leaves, v -> c.leaves = v),
                e("Leaf wind gusts (visual)", () -> c.leafGusts, v -> c.leafGusts = v),
                e("Leaf whirlwinds (visual)", () -> c.leafWhirlwinds, v -> c.leafWhirlwinds = v),
                e("Autumn leaf colors (visual)", () -> c.autumnLeafColors, v -> c.autumnLeafColors = v));
            case 4 -> List.of(
                e("Leaves", () -> c.leaves, v -> c.leaves = v),
                e("Pollen", () -> c.pollen, v -> c.pollen = v),
                e("Lightning ring", () -> c.lightningRing, v -> c.lightningRing = v),
                e("Elytra trail", () -> c.elytraTrail, v -> c.elytraTrail = v),
                e("Bow effects", () -> c.bowFx, v -> c.bowFx = v),
                e("Item glow effects", () -> c.itemFx, v -> c.itemFx = v),
                e("Block effects", () -> c.blockFx, v -> c.blockFx = v),
                e("Light glow", () -> c.lightGlow, v -> c.lightGlow = v),
                e("Torch smoke", () -> c.torchSmoke, v -> c.torchSmoke = v),
                e("Furnace effects", () -> c.furnaceFx, v -> c.furnaceFx = v),
                e("Lava effects", () -> c.lavaFx, v -> c.lavaFx = v),
                e("Block dust", () -> c.blockDust, v -> c.blockDust = v));
            default -> List.of(
                e("FPS guard", () -> c.fpsGuard, v -> c.fpsGuard = v),
                e("Cloud custom colors", () -> c.cloudCustomColors, v -> c.cloudCustomColors = v),
                e("Custom sky pipeline", () -> c.skyPipeline, v -> c.skyPipeline = v),
                e("Custom particle scale enabled", () -> c.particleScale >= 0.7f, v -> c.particleScale = VanillaGlowClient.perf = v ? 0.7f : 0.4f));
        };
        int columns = 2;
        int gap = 8;
        int buttonWidth = (this.width - 32 - gap) / columns;
        int startY = 78;
        int rows = Math.max(1, (this.height - startY - 35) / 29 - (page == 1 ? 1 : 0));
        int perPage = rows * columns;
        int subPages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        sub = Math.max(0, Math.min(sub, subPages - 1));
        List<Entry> shown = entries.subList(sub * perPage, Math.min(entries.size(), (sub + 1) * perPage));
        if (subPages > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                sub = (sub + subPages - 1) % subPages;
                rebuildWidgets();
            }).bounds(12, this.height - 34, 36, 22).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                sub = (sub + 1) % subPages;
                rebuildWidgets();
            }).bounds(this.width - 48, this.height - 34, 36, 22).build());
        }
        for (int i = 0; i < shown.size(); i++) {
            Entry entry = shown.get(i);
            int col = i % columns;
            int row = i / columns;
            int x = 12 + col * (buttonWidth + gap);
            int y = startY + row * 29;
            final Button[] holder = new Button[1];
            holder[0] = Button.builder(label(entry), b -> {
                entry.setter.accept(!entry.getter.getAsBoolean());
                c.preset = "custom";
                VGConfig.save();
                b.setMessage(label(entry));
            }).bounds(x, y, buttonWidth, 24).build();
            addRenderableWidget(holder[0]);
            refreshers.add(() -> holder[0].setMessage(label(entry)));
        }
        if (page == 1) {
            int intensityY = 78 + ((shown.size() + 1) / 2) * 29 + 2;
            addRenderableWidget(Button.builder(glassIntensityLabel(c), b -> {
                float current = c.glassEffectIntensity;
                c.glassEffectIntensity = current < 0.55f ? 0.7f : current < 0.85f ? 1.0f : current < 1.15f ? 1.3f : 0.4f;
                c.preset = "custom";
                VGConfig.save();
                b.setMessage(glassIntensityLabel(c));
            }).bounds(12, intensityY, Math.min(260, this.width - 24), 22).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
            c.preset = "custom";
            VGConfig.save();
            Minecraft.getInstance().gui.setScreen(parent);
        }).bounds(this.width / 2 - 104, this.height - 34, 100, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> {
            VGConfig.save();
            Minecraft.getInstance().gui.setScreen(parent);
        }).bounds(this.width / 2 + 4, this.height - 34, 100, 22).build());
    }

    private Component glassIntensityLabel(VGConfig c) {
        return Component.literal(String.format(java.util.Locale.ROOT, "WeatherGlass intensity: %.1fx (tap to cycle)", c.glassEffectIntensity));
    }

    private Entry e(String name, BooleanSupplier getter, Consumer<Boolean> setter) { return new Entry(name, getter, setter); }
    private Component label(Entry e) { return Component.literal((e.getter.getAsBoolean() ? "[ON]  " : "[OFF] ") + e.name); }
    private record Entry(String name, BooleanSupplier getter, Consumer<Boolean> setter) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, "VanillaGlow - " + PAGES[page] + " Modules", width / 2, 12, 0xFFFFFF);
        graphics.centeredText(font, "Client-only visuals. Ocean tab adds particles; no gameplay or fluid physics changes.", width / 2, 61, 0xA0D8FF);
    }

    @Override
    public boolean isPauseScreen() { return true; }
}
