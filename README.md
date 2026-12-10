# KultClient (Fabric 1.21.4)

Client utilitas bertema Natal. Right Shift = ClickGUI, tahan C = Zoom.

## Cara mendapatkan .jar (tanpa install apa pun) — GitHub Actions
1. Buat repository baru di GitHub, upload semua isi folder ini (termasuk folder `.github`).
2. Buka tab **Actions** -> workflow "Build KultClient" akan jalan otomatis (atau klik *Run workflow*).
3. Setelah selesai (centang hijau), buka run-nya -> bagian **Artifacts** -> unduh `KultClient-jar`.
4. Ekstrak zip-nya, ambil `KultClient-1.21.4-1.0.0.jar`.

## Build di komputer sendiri
Butuh JDK 21 dan Gradle 8.12: jalankan `gradle build`, hasilnya di `build/libs/`.

## Pemasangan
Taruh jar + Fabric API (1.21.4) di folder `.minecraft/mods`, jalankan dengan Fabric Loader 0.16.10+.
