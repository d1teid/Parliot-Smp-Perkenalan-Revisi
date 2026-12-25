# PARLIOT SMP - Grand Colosseum Introduction (Minecraft Java 26.3)

Satu inti (`core/`) dipakai oleh plugin Paper (`paper/`) dan mod Fabric (`fabric/`).

## Status pengujian
| Bagian | Status |
|---|---|
| Logika inti (member, keamanan pemain, urutan acara, kamera) | Diuji dengan server tiruan, `bash tests/run.sh` |
| Sintaks command dan ID entity/particle/suara/item/blok | Dicocokkan dengan data 26.3 (`tests/check_commands.py`, data `misode/mcmeta` tag `26.3-summary`) |
| Isi NBT/komponen di dalam command | **Belum diuji** |
| Kompilasi adapter Paper dan Fabric | **Belum** |
| Dijalankan di Minecraft | **Belum** |

## Membuat file .jar
**Lewat GitHub (tanpa install apa pun):**
1. Buat repository baru, unggah **isi** folder ini (termasuk folder `.github`; cara paling mudah: GitHub Desktop).
2. Buka tab **Actions**, pilih run `build`, tunggu sampai hijau.
3. Unduh artifact `PARLIOT-SMP-jars`.

**Di komputer (perlu JDK 25 dan internet):** `gradlew.bat build` (Windows) atau `./gradlew build`.
Hasilnya di `dist/`.

Kalau build merah, salin pesan error pertamanya ke Claude.

## Pasang
- **Paper 26.3:** taruh `PARLIOT-SMP-Paper.jar` di `plugins/`.
- **Fabric (Singleplayer):** Fabric Loader 0.20.1+, Fabric API 26.3, taruh `PARLIOT-SMP-Fabric.jar` di `mods/`.
  Cheats tidak perlu diaktifkan. Di LAN, tamu juga bisa memakai command admin.

Render distance minimal 8 chunk. Halaman kerajaan muncul di Y=150 di atas posisi pengetik command, dengan musik "Creator"
(volume diatur lewat slider Jukebox/Note Blocks). Pakai daerah datar; gunung tinggi bisa tampak menembus bangunan.

## Command
    /parliot add <nama>           (nama = username Minecraft supaya skinnya muncul)
    /parliot list
    /parliot info <nama>
    /parliot edit <nama> <nama|julukan|deskripsi|item|efek|urutan> <isi>
    /parliot remove <nama>
    /parliot perkenalan           (minimal 2 member)
    /parliot stop
Urutan 1 mendapat entrance Mace; urutan terakhir mendapat THE GOLDEN EXECUTION.
Paper: command admin butuh permission `parliot.admin` (bawaan: OP).

## Catatan desain
- Arena, gold block, dan helmet yang jatuh hanyalah display entity: tidak ada blok yang dipasang atau dihancurkan.
- Petir digambar dengan partikel (petir asli menimbulkan api). Tidak ada command damage.
- Zoom dilakukan dengan menggerakkan kamera; FOV tidak diubah.
- Posisi dan gamemode disimpan ke disk sebelum acara. Survival baru dikembalikan setelah teleport pulang berhasil;
  kalau gagal, pemain tetap spectator dan dicoba lagi.

## Tes pertama di game (pakai dunia baru, bukan dunia Hardcore utama)
1. Tambah 3 member, jalankan `perkenalan`, pastikan arena, kamera, dan aktor muncul.
2. Cek: Mace jatuh + getar, tusukan, gold block, helmet terpasang, fireworks, judul akhir.
3. Jalankan lagi lalu `/parliot stop` di tengah: posisi dan gamemode harus kembali, tidak ada sisa entity.
4. Jalankan lagi, **Save and Quit** di tengah, masuk lagi: harus kembali ke posisi semula.
