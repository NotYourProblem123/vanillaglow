package com.example.vanillaglow.fx;

import com.example.vanillaglow.VGConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Efek item jatuh: cincin di tanah (kecil -> besar, ukuran mengikuti item/jumlah tumpukan),
 * berkas cahaya tipis dan kilau untuk rarity uncommon ke atas. Warna mengikuti rarity item.
 */
public final class ItemFx {
    private ItemFx() {}

    private static final Map<ItemEntity, ItemGlowParticle> RINGS = new IdentityHashMap<>();
    private static final Random RNG = new Random();
    private static Object lastLevel;

    // COMMON, UNCOMMON, RARE, EPIC
    private static final float[][] COLORS = {
            {0.90f, 0.90f, 0.94f}, {1.00f, 0.94f, 0.39f}, {0.39f, 0.90f, 1.00f}, {0.90f, 0.43f, 1.00f}};

    private static int minRarity(String s) {
        if (s == null) return 0;
        return switch (s.toLowerCase()) { case "uncommon" -> 1; case "rare" -> 2; case "epic" -> 3; default -> 0; };
    }

    /** Jumlah item yang digambar vanilla menurut ukuran tumpukan (1..5). */
    private static int renderCount(int count) {
        return count <= 1 ? 1 : count <= 16 ? 2 : count <= 32 ? 3 : count <= 48 ? 4 : 5;
    }

    public static void tick(Minecraft mc, VGConfig cfg, float perf) {
        var level = mc.level;
        var p = mc.player;
        if (level == null || p == null || !cfg.itemFx) { RINGS.values().forEach(r -> r.remove()); RINGS.clear(); return; }
        if (lastLevel != level) { RINGS.clear(); lastLevel = level; }
        RINGS.values().removeIf(r -> !r.isAlive());

        // cari item baru tiap 5 tick (murah)
        if (p.tickCount % 5 == 0) {
            int cap = Math.max(4, Math.round(24 * perf));
            var items = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(20));
            items.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
            int min = minRarity(cfg.itemFxMinRarity);
            int shown = 0;
            for (ItemEntity e : items) {
                if (shown >= cap) break;
                shown++;
                if (RINGS.containsKey(e) || e.isRemoved()) continue;
                ItemStack st = e.getItem();
                int rar = Math.min(3, st.getRarity().ordinal());
                if (rar < min) continue;

                float[] c = COLORS[rar];
                // ukuran mengikuti item: tumpukan besar & block sedikit lebih lebar, tapi tetap kecil
                float target = 0.26f + 0.05f * renderCount(st.getCount()) + (st.getItem() instanceof BlockItem ? 0.04f : 0f);
                boolean beam = rar >= 1;
                float alpha = rar == 0 ? 0.45f : 0.8f;
                var ring = new ItemGlowParticle(level, Sprites.get("item_ring"), e, c[0], c[1], c[2], target, alpha, beam);
                RINGS.put(e, ring);
                mc.particleEngine.add(ring);
                if (beam) mc.particleEngine.add(new ItemBeamParticle(level, Sprites.get("item_beam"), ring));
            }
        }

        // kilau naik pelan dari cincin
        for (var en : RINGS.entrySet()) {
            var ring = en.getValue();
            if (!ring.beamOn || ring.grow < 0.8f) continue;
            if ((p.tickCount + System.identityHashCode(ring)) % 10 != 0) continue;
            ItemEntity e = en.getKey();
            double ang = RNG.nextDouble() * Math.PI * 2, r = ring.target * 0.8;
            TextureAtlasSprite[] f = new TextureAtlasSprite[4];
            for (int i = 0; i < 4; i++) f[i] = Sprites.get("glint_" + i);
            mc.particleEngine.add(new AmbientParticle(level, e.getX() + Math.cos(ang) * r, e.getY() + 0.1,
                    e.getZ() + Math.sin(ang) * r, f, AmbientParticle.Anim.CYCLE, false, 0.05f, 0.9f, 26,
                    0, 0.025, 0, 0.004, 4, 10).tint(ring.cr, ring.cg, ring.cb));
        }
    }
}
