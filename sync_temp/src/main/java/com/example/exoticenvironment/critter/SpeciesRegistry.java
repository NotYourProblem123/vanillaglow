package com.example.exoticenvironment.critter;

import com.example.exoticenvironment.ExoticEnvironmentClient;
import com.example.exoticenvironment.model.Anim;
import com.example.exoticenvironment.model.GeoModel;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Memuat species.json + model + animasi + tekstur sekali (lazy, saat masuk dunia). */
public final class SpeciesRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("exoticenvironment");
    private static final List<Species> ALL = new ArrayList<>();
    private static boolean loaded;

    private SpeciesRegistry() {}

    public static boolean ready() {
        return loaded && !ALL.isEmpty();
    }

    public static List<Species> all() {
        return ALL;
    }

    public static List<Species> of(Species.Kind kind) {
        List<Species> out = new ArrayList<>();
        for (Species s : ALL) if (s.kind == kind) out.add(s);
        return out;
    }

    /** Panggil ulang saat resource pack di-reload / ganti dunia kalau mau memuat ulang. */
    public static void reload() {
        loaded = false;
        ALL.clear();
        ensureLoaded();
    }

    public static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            JsonObject root = readJson("species.json");
            Map<String, GeoModel> models = new HashMap<>();
            Map<String, Map<String, Anim>> animFiles = new HashMap<>();
            Map<String, Anim.Bound[]> clipCache = new HashMap<>();

            for (JsonElement el : root.getAsJsonArray("species")) {
                JsonObject o = el.getAsJsonObject();
                String id = o.get("id").getAsString();
                try {
                    Species s = new Species();
                    s.id = id;
                    s.kind = Species.Kind.valueOf(o.get("kind").getAsString().toUpperCase(Locale.ROOT));

                    String geo = o.get("geo").getAsString();
                    GeoModel model = models.get(geo);
                    if (model == null) {
                        model = GeoModel.parse(readJson("geo/" + geo + ".geo.json"));
                        models.put(geo, model);
                    }
                    s.model = model;

                    String animName = o.get("anim").getAsString();
                    Map<String, Anim> anims = animFiles.get(animName);
                    if (anims == null) {
                        anims = Anim.parseFile(readJson("animations/" + animName + ".animation.json"));
                        animFiles.put(animName, anims);
                    }

                    s.idle = clips(o, "idle", geo, model, anims, clipCache);
                    s.move = clips(o, "move", geo, model, anims, clipCache);
                    s.glide = clips(o, "glide", geo, model, anims, clipCache);
                    if (s.idle == null) s.idle = s.move;
                    if (s.move == null) s.move = s.idle;
                    if (s.move == null) throw new IllegalStateException("tidak ada animasi");

                    JsonArray tex = o.getAsJsonArray("textures");
                    s.textures = new Identifier[tex.size()];
                    for (int i = 0; i < tex.size(); i++) {
                        s.textures[i] = Identifier.fromNamespaceAndPath(ExoticEnvironmentClient.MOD_ID,
                                "textures/entity/" + tex.get(i).getAsString() + ".png");
                    }

                    if (o.has("scale")) s.scale = o.get("scale").getAsFloat();
                    if (o.has("speed")) s.speed = o.get("speed").getAsFloat();
                    if (o.has("fleeSpeed")) s.fleeSpeed = o.get("fleeSpeed").getAsFloat();
                    if (o.has("fleeAnimSpeed")) s.fleeAnimSpeed = o.get("fleeAnimSpeed").getAsFloat();
                    if (o.has("renderDistance")) s.renderDistance = o.get("renderDistance").getAsFloat();
                    if (o.has("weight")) s.weight = Math.max(1, o.get("weight").getAsInt());
                    if (o.has("minY")) s.minY = o.get("minY").getAsInt();
                    if (o.has("maxY")) s.maxY = o.get("maxY").getAsInt();
                    if (o.has("habitat")) s.habitat = o.get("habitat").getAsString();
                    if (o.has("altMin")) s.altMin = o.get("altMin").getAsFloat();
                    if (o.has("altMax")) s.altMax = Math.max(s.altMin, o.get("altMax").getAsFloat());
                    if (o.has("flySpeed")) s.flySpeed = o.get("flySpeed").getAsFloat();
                    if (o.has("soloChance")) s.soloChance = o.get("soloChance").getAsFloat();
                    if (o.has("patterns")) {
                        JsonObject p = o.getAsJsonObject("patterns");
                        s.wPass = p.has("pass") ? p.get("pass").getAsInt() : 0;
                        s.wCross = p.has("cross") ? p.get("cross").getAsInt() : 0;
                        s.wCircle = p.has("circle") ? p.get("circle").getAsInt() : 0;
                        s.wSkim = p.has("skim") ? p.get("skim").getAsInt() : 0;
                        s.wZigzag = p.has("zigzag") ? p.get("zigzag").getAsInt() : 0;
                    }
                    if (o.has("group")) {
                        JsonArray g = o.getAsJsonArray("group");
                        s.groupMin = g.get(0).getAsInt();
                        s.groupMax = Math.max(s.groupMin, g.get(1).getAsInt());
                    }
                    ALL.add(s);
                } catch (Exception e) {
                    LOGGER.warn("[ExoticEnvironment] species '{}' dilewati: {}", id, e.toString());
                }
            }
            LOGGER.info("[ExoticEnvironment] {} species dimuat", ALL.size());
        } catch (Exception e) {
            LOGGER.error("[ExoticEnvironment] gagal membaca species.json", e);
        }
    }

    private static Anim.Bound[] clips(JsonObject o, String key, String geo, GeoModel model,
                                      Map<String, Anim> anims, Map<String, Anim.Bound[]> cache) {
        if (!o.has(key)) return null;
        JsonArray names = o.getAsJsonArray(key);
        StringBuilder ck = new StringBuilder(geo).append('|').append(o.get("anim").getAsString());
        for (JsonElement n : names) ck.append('|').append(n.getAsString());
        Anim.Bound[] cached = cache.get(ck.toString());
        if (cached != null) return cached;
        Anim.Bound[] out = new Anim.Bound[names.size()];
        for (int i = 0; i < out.length; i++) {
            String name = names.get(i).getAsString();
            Anim a = anims.get(name);
            if (a == null) throw new IllegalStateException("animasi '" + name + "' tidak ada");
            out[i] = a.bind(model);
        }
        cache.put(ck.toString(), out);
        return out;
    }

    private static JsonObject readJson(String path) throws Exception {
        Identifier id = Identifier.fromNamespaceAndPath(ExoticEnvironmentClient.MOD_ID, path);
        var res = Minecraft.getInstance().getResourceManager().getResource(id);
        if (res.isEmpty()) throw new IllegalStateException("file tidak ada: " + id);
        try (var in = res.get().open(); var r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }
}
