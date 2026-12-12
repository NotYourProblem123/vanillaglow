package com.example.vanillaglow.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

/** Ambil sprite dari atlas partikel (textures/particle/<name>.png milik mod ini). */
public final class Sprites {
    private Sprites() {}

    public static TextureAtlasSprite get(String name) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        return atlas.getSprite(Identifier.fromNamespaceAndPath("vanillaglow", name));
    }
}
