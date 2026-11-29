# VanillaGlow

Mod Fabric client-side untuk Minecraft 26.3: suasana ala shader tapi tetap vanilla, FPS ringan.
Fog per biome, awan gaya story-mode, aurora, bintang jatuh, burung gagak (visual saja), partikel debu/kunang-kunang/kabut.

## Build di GitHub
1. Buat repo baru, upload semua isi folder ini (termasuk folder `.github`).
2. Buka tab **Actions** > workflow **build** > tunggu hijau.
3. Jar ada di **Artifacts** (`vanillaglow-jar`), atau di Releases kalau lo push tag `v0.1.0`.
4. Kalau build merah, buka log langkah "Build" dan kirim error-nya ke gue.

## Status
- Sudah jalan: logika semua efek, tekstur (awan, partikel, gagak, aurora, bintang jatuh).
- Belum: render (mixin) dan pembacaan data dunia asli di `WorldSampler.java`.

## Build lokal
Butuh Java 25 dan Gradle 9.5.1: `gradle build`. Jar di `build/libs/`.

Cek versi di gradle.properties lewat https://fabricmc.net/develop jika ada error versi.
