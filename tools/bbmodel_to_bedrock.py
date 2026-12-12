#!/usr/bin/env python3
"""
Konversi file Blockbench (.bbmodel, format Modded Entity / Bedrock / Free) menjadi
<id>.geo.json (Bedrock geo 1.12.0) + <id>.animation.json (Bedrock animation 1.8.0)
yang dibaca langsung oleh mod Exotic Environment.

Pemakaian:
    python3 bbmodel_to_bedrock.py model.bbmodel nama_id [folder_output]
Hasil: <folder_output>/geo/<nama_id>.geo.json dan <folder_output>/animations/<nama_id>.animation.json
Nama animasi diubah ke huruf kecil (FLAPPING -> flapping) untuk dipakai di species.json.
"""
import json
import os
import re
import sys


def num(v):
    """Nilai keyframe Blockbench -> angka, atau string Molang kalau bukan angka."""
    if isinstance(v, (int, float)):
        return float(v)
    s = str(v).strip()
    if s == "":
        return 0.0
    if re.fullmatch(r"-?\d+(\.\d+)?", s):
        return float(s)
    return s


def cube_from_element(e):
    f, t = e["from"], e["to"]
    cube = {"origin": f, "size": [round(t[i] - f[i], 5) for i in range(3)]}
    if e.get("inflate"):
        cube["inflate"] = e["inflate"]
    rot = e.get("rotation") or [0, 0, 0]
    if any(rot):
        cube["pivot"] = e.get("origin", [0, 0, 0])
        cube["rotation"] = rot
    uv = {}
    for face, fd in e["faces"].items():
        if fd.get("texture") is None:  # face dimatikan di Blockbench
            continue
        u0, v0, u1, v1 = fd["uv"]
        uv[face] = {"uv": [u0, v0], "uv_size": [round(u1 - u0, 5), round(v1 - v0, 5)]}
    cube["uv"] = uv  # UV per-face = persis seperti preview Blockbench (mirror sudah termasuk)
    return cube


def convert(path, ident, outdir):
    d = json.load(open(path))
    res = d.get("resolution", {"width": 64, "height": 64})
    elements = {e["uuid"]: e for e in d["elements"] if e.get("type", "cube") == "cube"}
    groups = {g["uuid"]: g for g in d["groups"]}
    bones = []
    skipped = 0

    def take(el_uuid, bone):
        nonlocal skipped
        e = elements.get(el_uuid)
        if e is None or e.get("export") is False:
            skipped += 1
            return
        c = cube_from_element(e)
        if c["uv"]:
            bone["cubes"].append(c)

    def walk(node, parent):
        g = groups[node["uuid"]]
        bone = {"name": g["name"], "pivot": g.get("origin", [0, 0, 0]), "cubes": []}
        if any(g.get("rotation") or [0, 0, 0]):
            bone["rotation"] = g["rotation"]
        if parent:
            bone["parent"] = parent
        bones.append(bone)
        for ch in node.get("children", []):
            if isinstance(ch, str):
                take(ch, bone)
            else:
                walk(ch, g["name"])

    loose = {"name": "_loose", "pivot": [0, 0, 0], "cubes": []}
    for node in d["outliner"]:
        if isinstance(node, str):
            take(node, loose)
        else:
            walk(node, None)
    if loose["cubes"]:
        bones.insert(0, loose)

    names = [b["name"] for b in bones]
    assert len(names) == len(set(names)), "nama bone dobel"
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": f"geometry.{ident}",
                "texture_width": res["width"],
                "texture_height": res["height"],
            },
            "bones": bones,
        }],
    }

    anims = {}
    id2name = {uuid: g["name"] for uuid, g in groups.items()}
    for a in d.get("animations", []):
        out = {"loop": a.get("loop") == "loop", "bones": {}}
        max_t = 0.0
        for uuid, an in a.get("animators", {}).items():
            if an.get("type", "bone") != "bone":
                continue
            bname = an.get("name") or id2name.get(uuid)
            for kf in an.get("keyframes", []):
                ch = kf["channel"]
                if ch not in ("rotation", "position", "scale"):
                    continue
                t = round(float(kf["time"]), 4)
                max_t = max(max_t, t)
                dps = [[num(dp.get("x", 0)), num(dp.get("y", 0)), num(dp.get("z", 0))] for dp in kf["data_points"]]
                entry = {"pre": dps[0], "post": dps[1]} if len(dps) == 2 else {"post": dps[0]}
                if kf.get("interpolation") == "catmullrom":
                    entry["lerp_mode"] = "catmullrom"
                out["bones"].setdefault(bname, {}).setdefault(ch, {})[repr(t)] = entry
        out["animation_length"] = max(float(a.get("length", 0) or 0), max_t)
        anims[f"animation.{ident}.{a['name'].lower()}"] = out

    os.makedirs(os.path.join(outdir, "geo"), exist_ok=True)
    os.makedirs(os.path.join(outdir, "animations"), exist_ok=True)
    json.dump(geo, open(os.path.join(outdir, "geo", f"{ident}.geo.json"), "w"), separators=(",", ":"))
    json.dump({"format_version": "1.8.0", "animations": anims},
              open(os.path.join(outdir, "animations", f"{ident}.animation.json"), "w"), separators=(",", ":"))
    ncubes = sum(len(b["cubes"]) for b in bones)
    print(f"{ident}: {len(bones)} bone, {ncubes} cube ({skipped} dilewati), {len(anims)} animasi")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    convert(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else ".")
