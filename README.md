# VanillaGlow (termasuk Exotic Environment)

Mod Fabric client-side untuk Minecraft 26.3: suasana ala shader tapi tetap vanilla, FPS ringan.
Semua efek dibuat dari partikel + mixin kecil, tanpa shader pack. Tekstur dan kode orisinal.

## Fitur
**Langit dan awan**: awan gepeng pastel (warna ikut waktu/cuaca, tembus saat sunset), aurora, bintang jatuh,
bintang berkelip, halo bulan dan silau matahari, pelangi setelah hujan, kilat di dalam awan saat badai (tanpa flash layar).

**Cuaca dan kabut**: kabut tebal saat hujan/badai, golden hour, kabut pagi, hujan miring tertiup angin,
riak hujan, kabut tanah, cincin kejut petir, berkas sinar matahari.

**Dunia**: daun jatuh (hutan), serbuk sari (flower forest), kilau salju (biome dingin), abu dan bara (Nether),
kunang-kunang, debu cahaya, kupu-kupu di dekat bunga, gagak, kelelawar, burung kecil.

**Cahaya**: glow lembut di torch/lantern/glowstone/campfire + bara naik dari api.

**Air**: di bawah air ada berkas cahaya tembus, caustic di dasar, plankton, air lebih jernih dan toska.
Di atas air ada kilau matahari dan busa pantai.

**Aksi**: jejak elytra mulus, cincin sihir busur dan crossbow (membesar sesuai charge, ledakan saat dilepas),
efek item jatuh berwarna sesuai rarity.

## Makhluk 3D (Exotic Environment, sudah digabung)
Makhluk ambient 3D yang cuma ada di client (bukan Entity, tanpa packet, aman di server vanilla):
ikan yang lari saat pemain mendekat, kepiting/bintang laut/sea slug yang masuk pasir, hiasan dasar laut (anemone, urchin),
dan burung (pelikan, camar, gagak, elang, merpati, dll) yang terbang dengan pola acak. Kode ada di package
`com.example.exoticenvironment`, aset di `assets/exoticenvironment`, config sendiri di `config/exoticenvironment.json`.

Penggabungan dengan VanillaGlow:
- Satu mod, dua entrypoint client. Hapus jar `exoticenvironment` yang lama dari folder `mods` supaya tidak dobel.
- Toggle `exoticEnvironment` di `config/vanillaglow.json` (preset `low` mematikannya).
- Batas jumlah makhluk ikut **penjaga FPS** VanillaGlow (FPS turun, makhluk berkurang).
- Kalau burung 3D aktif, gagak dan burung sprite VanillaGlow otomatis dimatikan (kelelawar tetap).

**Lisensi aset:** model burung berasal dari Fowl Play (MIT, lihat `THIRD_PARTY_NOTICES.md`). Model ikan, kepiting, pelikan,
anemone, dan urchin berasal dari paket "Angling" yang lisensinya belum dipastikan. Cek dulu sebelum mod ini dipublikasikan.

## Aurora dan pelangi (jalur render sendiri)
Aurora dan pelangi digambar sebagai mesh statis di pass langit (`sky/SkyLayer.java` + `SkyRendererMixin`),
bukan partikel: menempel pada koordinat dunia seperti bintang, tanpa parallax dan tidak ikut posisi pemain.
Pelangi selalu berlawanan matahari. Kalau jalur ini gagal atau dimatikan (`skyPipeline: false`),
otomatis kembali ke versi partikel.

## Config
`.minecraft/config/vanillaglow.json`. `preset`: `low` | `medium` | `high` | `custom`.
Toggle per efek, `particleScale`, `fpsGuard` (kurangi partikel otomatis kalau FPS < `minFps`),
`itemFxMinRarity`.

## Build di GitHub
1. Upload semua isi folder ini ke repo (termasuk `.github`).
2. Tab **Actions** > workflow **build**. Jar ada di Artifacts (`vanillaglow-jar`).
3. Kalau merah, buka log langkah "Build" dan lihat baris `error:`.

## Build lokal
Java 25 dan Gradle 9.8.0: `gradle build`. Jar di `build/libs/`.
Cek versi di `gradle.properties` lewat https://fabricmc.net/develop jika ada error versi.

## Catatan
Preview tekstur ada di `docs/previews/`. Mixin: fog, hujan miring, warna awan. Semua pembacaan data dunia lewat `WorldSampler.java`.

## VanillaGlow Settings Menu (26.3 Fabric)

Open the in-game module menu with **O**. Modules are grouped into Sky, Weather, Nature, World, and Performance tabs. Tap `[ON]` / `[OFF]` to toggle each module; changes are written to `.minecraft/config/vanillaglow.json` and the preset switches to `custom` so the selected values are retained.

## VanillaGlow Ocean (client-side visual layer)

The Ocean tab controls cosmetic client-only particle effects: shoreline foam, surface sun glitter, underwater caustics, plankton, and rain/storm spray. These effects do not modify fluid blocks, collision, boat/entity physics, damage, or server gameplay. They use VanillaGlow's own particle textures and renderer. This is a visual-only implementation inspired by the feature category of ocean-wave mods; it does not include Whitecap's GPU-displaced wave surface or physics system.
