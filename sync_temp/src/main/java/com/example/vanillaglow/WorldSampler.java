package com.example.vanillaglow;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;

/**
 * SATU-SATUNYA tempat yang baca data dunia Minecraft. Waktu, cuaca, langit, dan biome.
 */
public final class WorldSampler {
    private WorldSampler() {}

    public record Sample(float daylight, float sunset, float rain, float thunder, boolean canSeeSky,
                         float coldBias, boolean overworld, float morning, int dayTick,
                         boolean forest, boolean flowerForest, boolean nether) {}

    private static final Sample DEFAULT = new Sample(1f, 0f, 0f, 0f, true, 0f, true, 0f, 6000, false, false, false);

    public static Sample sample(Minecraft client) {
        var level = client.level;
        var player = client.player;
        if (level == null || player == null) return DEFAULT;

        if (level.dimension() != Level.OVERWORLD) {
            return new Sample(1f, 0f, 0f, 0f, false, 0f, false, 0f, 6000, false, false,
                    level.dimension() == Level.NETHER);
        }

        // Waktu hari vanilla: 0 = matahari terbit, 6000 = siang, 12000 = terbenam, 18000 = tengah malam
        long t = Math.floorMod(level.getDefaultClockTime(), 24000L);
        double sun = Math.sin(2.0 * Math.PI * t / 24000.0);
        float daylight = (float) Math.max(0.0, Math.min(1.0, 0.5 + 1.4 * sun));
        float sunset = (float) Math.max(0.0, 1.0 - Math.abs(sun) / 0.3);
        float morning = t < 3000 ? 1f - t / 3000f : 0f;

        float rain = level.getRainLevel(1f);
        float thunder = level.getThunderLevel(1f);
        boolean canSeeSky = level.canSeeSky(player.blockPosition());

        var biome = level.getBiome(player.blockPosition());
        boolean forest = biome.is(BiomeTags.IS_FOREST);
        boolean flower = biome.is(Biomes.FLOWER_FOREST);
        float temp = biome.value().getBaseTemperature();
        float cold = Math.max(0f, Math.min(1f, (0.3f - temp) / 0.5f));

        return new Sample(daylight, sunset, rain, thunder, canSeeSky, cold, true, morning, (int) t,
                forest, flower, false);
    }
}
