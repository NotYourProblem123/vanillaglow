package com.example.exoticenvironment.critter;

import com.example.exoticenvironment.model.Anim;
import com.example.exoticenvironment.model.GeoModel;
import net.minecraft.resources.Identifier;

/** Definisi satu jenis makhluk (dibaca dari species.json). */
public final class Species {
    public enum Kind { FISH, BURROWER, DECOR, BIRD }

    public String id;
    public Kind kind;
    public GeoModel model;
    public Identifier[] textures;
    public Anim.Bound[] idle, move, glide;

    public float scale = 1f;
    public float speed = 0.04f;
    public float fleeSpeed = 0.18f;
    public float fleeAnimSpeed = 2f;
    public float renderDistance = 0f; // 0 = pakai config
    public int weight = 1;
    public int groupMin = 1, groupMax = 1;
    public int minY = -64, maxY = 320;
    public String habitat = "shore";
    /** Burung: tinggi terbang di atas player (blok) dan kecepatan (blok/tick). */
    public float altMin = 26f, altMax = 40f, flySpeed = 0.6f;
    /** Bobot pola terbang: lewat di atas, menyeberang kiri-kanan, berputar, terbang rendah, zig-zag. */
    public int wPass = 3, wCross = 2, wCircle = 0, wSkim = 0, wZigzag = 0;
    /** Peluang terbang sendirian (bukan kawanan). */
    public float soloChance = 0.35f;
}
