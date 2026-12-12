package com.example.exoticenvironment.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Model Bedrock geo.json (format 1.12) yang di-bake sekali menjadi array float datar.
 * Konvensi koordinat/rotasi sama dengan GeckoLib (sumbu X dibalik, rotasi X/Y dinegasikan),
 * jadi model dari Blockbench tampil dengan benar.
 */
public final class GeoModel {
    private static final class Cube {
        float px, py, pz, rx, ry, rz;
        boolean rotated;
        float[] quads;   // per quad: 4 vertex * (x, y, z, u, v)
        float[] normals; // per quad: nx, ny, nz
        int count;
    }

    private static final class Bone {
        String name;
        int parent = -1;
        float px, py, pz, rx, ry, rz;
        Cube[] cubes = new Cube[0];
        int[] children = new int[0];
    }

    private final Bone[] bones;
    private final int[] roots;
    private final Matrix4f[] mats;
    private final Matrix4f cubeMat = new Matrix4f();
    private final Vector3f tp = new Vector3f();
    private final Vector3f tn = new Vector3f();

    private GeoModel(Bone[] bones, int[] roots) {
        this.bones = bones;
        this.roots = roots;
        this.mats = new Matrix4f[bones.length];
        for (int i = 0; i < mats.length; i++) mats[i] = new Matrix4f();
    }

    public int boneCount() {
        return bones.length;
    }

    public String boneName(int i) {
        return bones[i].name;
    }

    /** Isi pose dengan nilai netral: pos 0, rot 0, scale 1. */
    public void resetPose(float[] pose) {
        for (int i = 0; i < bones.length; i++) {
            int o = i * 9;
            pose[o] = pose[o + 1] = pose[o + 2] = 0f;
            pose[o + 3] = pose[o + 4] = pose[o + 5] = 0f;
            pose[o + 6] = pose[o + 7] = pose[o + 8] = 1f;
        }
    }

    // ------------------------------------------------------------------ parsing

    public static GeoModel parse(JsonObject root) {
        JsonObject g = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        JsonObject desc = g.getAsJsonObject("description");
        int tw = desc.has("texture_width") ? desc.get("texture_width").getAsInt() : 64;
        int th = desc.has("texture_height") ? desc.get("texture_height").getAsInt() : 64;

        JsonArray ba = g.getAsJsonArray("bones");
        int n = ba.size();
        Bone[] bones = new Bone[n];
        String[] parentNames = new String[n];
        Map<String, Integer> index = new HashMap<>();

        for (int i = 0; i < n; i++) {
            JsonObject bj = ba.get(i).getAsJsonObject();
            Bone b = new Bone();
            b.name = bj.get("name").getAsString();
            index.put(b.name, i);
            parentNames[i] = bj.has("parent") ? bj.get("parent").getAsString() : null;

            float[] pv = vec3(bj, "pivot");
            b.px = -pv[0] / 16f;
            b.py = pv[1] / 16f;
            b.pz = pv[2] / 16f;
            float[] rt = vec3(bj, "rotation");
            b.rx = (float) Math.toRadians(-rt[0]);
            b.ry = (float) Math.toRadians(-rt[1]);
            b.rz = (float) Math.toRadians(rt[2]);

            boolean boneMirror = bj.has("mirror") && bj.get("mirror").getAsBoolean();
            float boneInflate = bj.has("inflate") ? bj.get("inflate").getAsFloat() : 0f;

            List<Cube> cubes = new ArrayList<>();
            if (bj.has("cubes")) {
                for (JsonElement ce : bj.getAsJsonArray("cubes")) {
                    cubes.add(parseCube(ce.getAsJsonObject(), boneMirror, boneInflate, tw, th));
                }
            }
            b.cubes = cubes.toArray(new Cube[0]);
            bones[i] = b;
        }

        List<List<Integer>> kids = new ArrayList<>();
        for (int i = 0; i < n; i++) kids.add(new ArrayList<>());
        List<Integer> roots = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Integer p = parentNames[i] == null ? null : index.get(parentNames[i]);
            if (p == null) {
                roots.add(i);
            } else {
                bones[i].parent = p;
                kids.get(p).add(i);
            }
        }
        for (int i = 0; i < n; i++) {
            bones[i].children = kids.get(i).stream().mapToInt(Integer::intValue).toArray();
        }
        return new GeoModel(bones, roots.stream().mapToInt(Integer::intValue).toArray());
    }

    private static float[] vec3(JsonObject o, String key) {
        float[] r = new float[3];
        if (o.has(key) && o.get(key).isJsonArray()) {
            JsonArray a = o.getAsJsonArray(key);
            for (int i = 0; i < 3 && i < a.size(); i++) r[i] = a.get(i).getAsFloat();
        }
        return r;
    }

    // arah: 0 WEST, 1 EAST, 2 NORTH, 3 SOUTH, 4 UP, 5 DOWN
    private static final String[] FACE_NAMES = {"west", "east", "north", "south", "up", "down"};
    private static final int[] FACE_AXIS = {0, 0, 2, 2, 1, 1};
    private static final float[][] FACE_NORMAL = {{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {0, 1, 0}, {0, -1, 0}};

    private static Cube parseCube(JsonObject cj, boolean boneMirror, float boneInflate, int tw, int th) {
        float[] origin = vec3(cj, "origin");
        float[] size = vec3(cj, "size");
        float[] pivot = vec3(cj, "pivot");
        float[] rot = vec3(cj, "rotation");
        boolean mirror = cj.has("mirror") ? cj.get("mirror").getAsBoolean() : boneMirror;
        float inflate = cj.has("inflate") ? cj.get("inflate").getAsFloat() : boneInflate;

        Cube c = new Cube();
        c.px = -pivot[0] / 16f;
        c.py = pivot[1] / 16f;
        c.pz = pivot[2] / 16f;
        c.rx = (float) Math.toRadians(-rot[0]);
        c.ry = (float) Math.toRadians(-rot[1]);
        c.rz = (float) Math.toRadians(rot[2]);
        c.rotated = rot[0] != 0f || rot[1] != 0f || rot[2] != 0f;

        float s = 1f / 16f;
        float ox = -(origin[0] + size[0]) * s, oy = origin[1] * s, oz = origin[2] * s;
        float vx = size[0] * s, vy = size[1] * s, vz = size[2] * s, inf = inflate * s;
        float x0 = ox - inf, x1 = ox + vx + inf, y0 = oy - inf, y1 = oy + vy + inf, z0 = oz - inf, z1 = oz + vz + inf;

        float[] blb = {x0, y0, z0}, brb = {x0, y0, z1}, tlb = {x0, y1, z0}, trb = {x0, y1, z1};
        float[] tlf = {x1, y1, z0}, trf = {x1, y1, z1}, blf = {x1, y0, z0}, brf = {x1, y0, z1};

        JsonElement uvEl = cj.get("uv");
        boolean boxUv = uvEl == null || uvEl.isJsonArray();

        float[][][] faceVerts = {
                mirror ? new float[][]{tlf, trf, brf, blf} : new float[][]{trb, tlb, blb, brb},
                mirror ? new float[][]{trb, tlb, blb, brb} : new float[][]{tlf, trf, brf, blf},
                {tlb, tlf, blf, blb},
                {trf, trb, brb, brf},
                (mirror && !boxUv) ? new float[][]{blb, blf, brf, brb} : new float[][]{trb, trf, tlf, tlb},
                (mirror && !boxUv) ? new float[][]{trb, trf, tlf, tlb} : new float[][]{blb, blf, brf, brb},
        };

        float[] quads = new float[6 * 20];
        float[] normals = new float[6 * 3];
        int count = 0;

        for (int d = 0; d < 6; d++) {
            int axis = FACE_AXIS[d];
            if (size[0] == 0f) {
                if (axis != 0) continue;
            } else if (size[1] == 0f) {
                if (axis != 1) continue;
            } else if (size[2] == 0f) {
                if (axis != 2) continue;
            }

            float u, v, w, h;
            if (boxUv) {
                float bu = 0f, bv = 0f;
                if (uvEl != null) {
                    JsonArray ua = uvEl.getAsJsonArray();
                    bu = ua.get(0).getAsFloat();
                    bv = ua.get(1).getAsFloat();
                }
                float sx = (float) Math.floor(size[0]), sy = (float) Math.floor(size[1]), sz = (float) Math.floor(size[2]);
                switch (d) {
                    case 0 -> { u = bu + sz + sx; v = bv + sz; w = sz; h = sy; }
                    case 1 -> { u = bu; v = bv + sz; w = sz; h = sy; }
                    case 2 -> { u = bu + sz; v = bv + sz; w = sx; h = sy; }
                    case 3 -> { u = bu + sz + sx + sz; v = bv + sz; w = sx; h = sy; }
                    case 4 -> { u = bu + sz; v = bv; w = sx; h = sz; }
                    default -> { u = bu + sz + sx; v = bv + sz; w = sx; h = -sz; }
                }
            } else {
                JsonObject uo = uvEl.getAsJsonObject();
                if (!uo.has(FACE_NAMES[d])) continue;
                JsonObject fo = uo.getAsJsonObject(FACE_NAMES[d]);
                JsonArray ua = fo.getAsJsonArray("uv");
                JsonArray sa = fo.has("uv_size") ? fo.getAsJsonArray("uv_size") : null;
                u = ua.get(0).getAsFloat();
                v = ua.get(1).getAsFloat();
                w = sa != null ? sa.get(0).getAsFloat() : 0f;
                h = sa != null ? sa.get(1).getAsFloat() : 0f;
            }

            float u0 = u / tw, v0 = v / th, uW = (u + w) / tw, vH = (v + h) / th;
            float nx = FACE_NORMAL[d][0];
            if (!mirror) {
                float tmp = uW;
                uW = u0;
                u0 = tmp;
            } else {
                nx = -nx;
            }
            float[] us = {u0, uW, uW, u0};
            float[] vs = {v0, v0, vH, vH};
            float[][] fv = faceVerts[d];
            int base = count * 20;
            for (int k = 0; k < 4; k++) {
                int o = base + k * 5;
                quads[o] = fv[k][0];
                quads[o + 1] = fv[k][1];
                quads[o + 2] = fv[k][2];
                quads[o + 3] = us[k];
                quads[o + 4] = vs[k];
            }
            normals[count * 3] = nx;
            normals[count * 3 + 1] = FACE_NORMAL[d][1];
            normals[count * 3 + 2] = FACE_NORMAL[d][2];
            count++;
        }
        c.quads = quads;
        c.normals = normals;
        c.count = count;
        return c;
    }

    // ------------------------------------------------------------------ rendering

    /**
     * Gambar model. base = matriks dunia/kamera (sudah termasuk posisi, yaw, skala makhluk).
     * pose = 9 float per bone (lihat Anim.Bound.apply).
     */
    public void render(Matrix4f base, VertexConsumer vc, float[] pose, int light, int overlay, int color) {
        for (int r : roots) renderBone(r, base, vc, pose, light, overlay, color);
    }

    private void renderBone(int i, Matrix4f parent, VertexConsumer vc, float[] pose, int light, int overlay, int color) {
        Bone b = bones[i];
        Matrix4f m = mats[i].set(parent);
        int o = i * 9;

        float tx = pose[o], ty = pose[o + 1], tz = pose[o + 2];
        if (tx != 0f || ty != 0f || tz != 0f) m.translate(-tx / 16f, ty / 16f, tz / 16f);
        m.translate(b.px, b.py, b.pz);
        float rx = b.rx + pose[o + 3], ry = b.ry + pose[o + 4], rz = b.rz + pose[o + 5];
        if (rx != 0f || ry != 0f || rz != 0f) m.rotateZYX(rz, ry, rx);
        float sx = pose[o + 6], sy = pose[o + 7], sz = pose[o + 8];
        if (sx != 1f || sy != 1f || sz != 1f) m.scale(sx, sy, sz);
        m.translate(-b.px, -b.py, -b.pz);

        for (Cube c : b.cubes) renderCube(c, m, vc, light, overlay, color);
        for (int child : b.children) renderBone(child, m, vc, pose, light, overlay, color);
    }

    private void renderCube(Cube c, Matrix4f m, VertexConsumer vc, int light, int overlay, int color) {
        Matrix4f cm = cubeMat.set(m);
        if (c.rotated) {
            cm.translate(c.px, c.py, c.pz);
            cm.rotateZYX(c.rz, c.ry, c.rx);
            cm.translate(-c.px, -c.py, -c.pz);
        }
        float[] q = c.quads;
        for (int i = 0; i < c.count; i++) {
            cm.transformDirection(c.normals[i * 3], c.normals[i * 3 + 1], c.normals[i * 3 + 2], tn).normalize();
            int base = i * 20;
            for (int k = 0; k < 4; k++) {
                int o = base + k * 5;
                cm.transformPosition(q[o], q[o + 1], q[o + 2], tp);
                vc.addVertex(tp.x, tp.y, tp.z, color, q[o + 3], q[o + 4], overlay, light, tn.x, tn.y, tn.z);
            }
        }
    }
}
