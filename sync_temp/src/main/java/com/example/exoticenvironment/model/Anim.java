package com.example.exoticenvironment.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Satu klip animasi Bedrock (animation.json 1.8) lengkap dengan keyframe, easing, dan Molang. */
public final class Anim {
    public final boolean loop;
    public final float length;
    private final Map<String, BoneAnim> bones = new HashMap<>();

    private Anim(boolean loop, float length) {
        this.loop = loop;
        this.length = length;
    }

    static final class BoneAnim {
        Channel rot, pos, scale;
    }

    static final class Channel {
        final float[] times;
        final Molang.Expr[][] pre, post;
        final int[] ease;
        final boolean[] smooth; // lerp_mode = catmullrom

        Channel(float[] times, Molang.Expr[][] pre, Molang.Expr[][] post, int[] ease, boolean[] smooth) {
            this.times = times;
            this.pre = pre;
            this.post = post;
            this.ease = ease;
            this.smooth = smooth;
        }

        void sample(float time, float[] out) {
            int n = times.length;
            if (n == 1 || time <= times[0]) {
                eval(post[0], time, out);
                return;
            }
            if (time >= times[n - 1]) {
                eval(post[n - 1], time, out);
                return;
            }
            int i = 0;
            while (i < n - 2 && time >= times[i + 1]) i++;
            float span = times[i + 1] - times[i];
            float f = span <= 0f ? 1f : (time - times[i]) / span;
            Molang.Expr[] a = post[i], b = pre[i + 1];
            if (smooth[i] || smooth[i + 1]) {
                Molang.Expr[] p0 = post[Math.max(i - 1, 0)], p3 = post[Math.min(i + 2, n - 1)];
                float f2 = f * f, f3 = f2 * f;
                for (int k = 0; k < 3; k++) {
                    float v0 = p0[k].eval(time), v1 = a[k].eval(time), v2 = b[k].eval(time), v3 = p3[k].eval(time);
                    out[k] = 0.5f * ((2f * v1) + (-v0 + v2) * f + (2f * v0 - 5f * v1 + 4f * v2 - v3) * f2
                            + (-v0 + 3f * v1 - 3f * v2 + v3) * f3);
                }
                return;
            }
            float e = Easing.apply(ease[i + 1], f);
            for (int k = 0; k < 3; k++) {
                float av = a[k].eval(time);
                out[k] = av + (b[k].eval(time) - av) * e;
            }
        }

        private static void eval(Molang.Expr[] v, float time, float[] out) {
            out[0] = v[0].eval(time);
            out[1] = v[1].eval(time);
            out[2] = v[2].eval(time);
        }
    }

    // ------------------------------------------------------------------ parsing

    /** Parse satu file *.animation.json menjadi peta nama-pendek -> klip ("animation.crab.moving" -> "moving"). */
    public static Map<String, Anim> parseFile(JsonObject root) {
        Map<String, Anim> out = new HashMap<>();
        JsonObject anims = root.getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> e : anims.entrySet()) {
            String key = e.getKey();
            out.put(key.substring(key.lastIndexOf('.') + 1), parse(e.getValue().getAsJsonObject()));
        }
        return out;
    }

    private static Anim parse(JsonObject o) {
        boolean loop = o.has("loop") && o.get("loop").isJsonPrimitive() && o.get("loop").getAsJsonPrimitive().isBoolean()
                && o.get("loop").getAsBoolean();
        float maxKey = 0f;
        Map<String, BoneAnim> bones = new HashMap<>();
        if (o.has("bones")) {
            for (Map.Entry<String, JsonElement> be : o.getAsJsonObject("bones").entrySet()) {
                JsonObject bj = be.getValue().getAsJsonObject();
                BoneAnim ba = new BoneAnim();
                ba.rot = channel(bj, "rotation");
                ba.pos = channel(bj, "position");
                ba.scale = channel(bj, "scale");
                for (Channel c : new Channel[]{ba.rot, ba.pos, ba.scale}) {
                    if (c != null) maxKey = Math.max(maxKey, c.times[c.times.length - 1]);
                }
                bones.put(be.getKey(), ba);
            }
        }
        float length = o.has("animation_length") ? o.get("animation_length").getAsFloat() : maxKey;
        Anim a = new Anim(loop, length);
        a.bones.putAll(bones);
        return a;
    }

    private static Channel channel(JsonObject bone, String key) {
        if (!bone.has(key)) return null;
        JsonElement el = bone.get(key);
        if (el.isJsonPrimitive() || el.isJsonArray()) return single(vec(el));
        JsonObject o = el.getAsJsonObject();
        if (o.has("vector") || o.has("post") || o.has("pre")) {
            Molang.Expr[] post = vec(o.has("post") ? o.get("post") : o.get("vector"));
            return single(post);
        }
        List<Map.Entry<Float, JsonElement>> keys = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            try {
                keys.add(Map.entry(Float.parseFloat(e.getKey()), e.getValue()));
            } catch (NumberFormatException ignored) {
            }
        }
        if (keys.isEmpty()) return null;
        keys.sort(Map.Entry.comparingByKey());
        int n = keys.size();
        float[] times = new float[n];
        Molang.Expr[][] pre = new Molang.Expr[n][], post = new Molang.Expr[n][];
        int[] ease = new int[n];
        boolean[] smooth = new boolean[n];
        for (int i = 0; i < n; i++) {
            times[i] = keys.get(i).getKey();
            JsonElement v = keys.get(i).getValue();
            if (v.isJsonObject()) {
                JsonObject vo = v.getAsJsonObject();
                JsonElement p = vo.has("post") ? vo.get("post") : vo.get("vector");
                post[i] = vec(p);
                pre[i] = vo.has("pre") ? vec(vo.get("pre")) : post[i];
                if (vo.has("easing")) ease[i] = Easing.id(vo.get("easing").getAsString());
                if (vo.has("lerp_mode")) smooth[i] = "catmullrom".equals(vo.get("lerp_mode").getAsString());
            } else {
                post[i] = vec(v);
                pre[i] = post[i];
            }
        }
        return new Channel(times, pre, post, ease, smooth);
    }

    private static Channel single(Molang.Expr[] v) {
        return new Channel(new float[]{0f}, new Molang.Expr[][]{v}, new Molang.Expr[][]{v}, new int[]{0}, new boolean[]{false});
    }

    private static Molang.Expr[] vec(JsonElement el) {
        if (el == null) return new Molang.Expr[]{Molang.constant(0), Molang.constant(0), Molang.constant(0)};
        if (el.isJsonPrimitive()) {
            Molang.Expr e = expr(el.getAsJsonPrimitive());
            return new Molang.Expr[]{e, e, e};
        }
        JsonArray a = el.getAsJsonArray();
        Molang.Expr[] r = new Molang.Expr[3];
        for (int i = 0; i < 3; i++) {
            r[i] = i < a.size() && a.get(i).isJsonPrimitive() ? expr(a.get(i).getAsJsonPrimitive()) : Molang.constant(0f);
        }
        return r;
    }

    private static Molang.Expr expr(JsonPrimitive p) {
        return p.isNumber() ? Molang.constant(p.getAsFloat()) : Molang.parse(p.getAsString());
    }

    // ------------------------------------------------------------------ sampling

    public Bound bind(GeoModel model) {
        BoneAnim[] arr = new BoneAnim[model.boneCount()];
        for (int i = 0; i < arr.length; i++) arr[i] = bones.get(model.boneName(i));
        return new Bound(this, arr);
    }

    /** Klip yang sudah dipetakan ke indeks bone model tertentu (tanpa lookup string saat render). */
    public static final class Bound {
        private final Anim anim;
        private final BoneAnim[] byBone;
        private final float[] tmp = new float[3];

        private Bound(Anim anim, BoneAnim[] byBone) {
            this.anim = anim;
            this.byBone = byBone;
        }

        /** Tulis nilai klip ke array pose (9 float per bone: pos xyz, rot xyz radian, scale xyz). */
        public void apply(float elapsed, float[] pose) {
            float time;
            if (anim.length > 0.0001f) {
                time = anim.loop ? elapsed % anim.length : Math.min(elapsed, anim.length);
            } else {
                time = elapsed;
            }
            for (int i = 0; i < byBone.length; i++) {
                BoneAnim ba = byBone[i];
                if (ba == null) continue;
                int o = i * 9;
                if (ba.pos != null) {
                    ba.pos.sample(time, tmp);
                    pose[o] = tmp[0];
                    pose[o + 1] = tmp[1];
                    pose[o + 2] = tmp[2];
                }
                if (ba.rot != null) {
                    ba.rot.sample(time, tmp);
                    pose[o + 3] = (float) Math.toRadians(-tmp[0]);
                    pose[o + 4] = (float) Math.toRadians(-tmp[1]);
                    pose[o + 5] = (float) Math.toRadians(tmp[2]);
                }
                if (ba.scale != null) {
                    ba.scale.sample(time, tmp);
                    pose[o + 6] = tmp[0];
                    pose[o + 7] = tmp[1];
                    pose[o + 8] = tmp[2];
                }
            }
        }
    }
}
