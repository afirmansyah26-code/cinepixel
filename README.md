# CinePixel v1.0.5

Aplikasi streaming film dan serial TV **Hybrid 1 APK** untuk **Android Mobile (HP & Tablet)** dan **Android TV / Google TV**. Dibangun dengan Kotlin, Jetpack Compose (Material 3 + TV Material 3), dan AndroidX Media3 (ExoPlayer) menggunakan arsitektur direct **v5.0.4** (tanpa server backend VPS), dengan ukuran APK release hanya **~4,2 MB**.

- **Package ID**: `com.cinepixel.app` *(aman dipasang berdampingan dengan Pixel TV)*
- **Tema**: Cinema Dark — Hitam OLED (`#0B0B0F`) dengan aksen Merah Crimson (`#E50914`)
- **Kompatibilitas**: Android 8.0+ (`minSdk 26`, `targetSdk 35`)
- **Bahasa**: Bilingual (Bahasa Indonesia & English mengikuti bahasa sistem)

---

## Wajib Login Akun IDLIX Sebelum Memutar Tayangan

Sehubungan dengan pembaruan backend IDLIX dan proteksi Cloudflare Turnstile, pengguna disarankan/wajib masuk dengan akun IDLIX (gratis) sebelum memutar film atau serial TV:

1. Daftar akun IDLIX secara gratis melalui browser HP atau komputer.
2. Buka **CinePixel**, masuk ke menu **Akun** (tab paling kanan di HP, atau sidebar kiri di Android TV).
3. Login menggunakan email/username dan kata sandi akun IDLIX Anda.
4. Jika muncul batas perangkat (`AUTH_DEVICE_LIMIT_REACHED`), pilih **Ganti & Masuk** pada dialog konfirmasi.
5. **Privasi**: Kredensial dan cookie sesi hanya tersimpan secara lokal di perangkat Anda dan tidak pernah ditanam di dalam APK.

---

## Perubahan Terbaru — v1.0.5

- **Pencarian subtitle SubDL lengkap**: query judul dibersihkan dari tahun dan tag kualitas, serial menyertakan musim/episode, pencarian manual plus daftar kandidat judul, dan error terstruktur (kunci tidak valid, kuota, jaringan).
- **Kunci SubDL Default atau Custom**: mode bawaan menyembunyikan kunci internal; mode custom menyimpan kunci sendiri dan bisa diuji langsung di Pengaturan TV maupun Akun mobile.
- **Tampilan subtitle**: warna latar, warna teks, kotak subtitle, ukuran, dan posisi disimpan lokal, dengan editor posisi untuk remote TV dan sentuhan mobile.

Lihat [CHANGELOG.md](CHANGELOG.md) untuk riwayat lengkap.

---

## Perubahan Sebelumnya — v1.0.3

- **Perbaikan pemutaran HLS** (`Failed to fetch HLS master playlist` / `Invalid playback redemption`): body redeem kini selalu mengirim `mode: "browser"` sesuai protokol situs resmi.
- **Domain mirror `z4.idlixku.com`**: domain default diperbarui dari `z3` yang sudah dialihkan, dan URL mirror lama otomatis dimigrasikan.
- **Redeem URL dinormalisasi**: claim IDLIX diarahkan ke `{origin}/api/watch/session/redeem` tanpa kandidat URL yang 404 atau fallback yang menolak claim IDLIX.

Lihat [CHANGELOG.md](CHANGELOG.md) untuk riwayat lengkap.

---

## Fitur Utama

### Hybrid Otomatis (1 APK untuk HP & TV)
- **Android Mobile (HP & Tablet)**:
  - **Bottom Navigation 5 tab**: *Beranda, Film, Serial, Cari, Akun* (tab Akun memuat Login IDLIX, Riwayat Tontonan, dan Pengaturan).
  - Hero Banner portrait, horizontal swimlane, dan katalog **grid 3 kolom** dengan filter kategori (*Populer, Terbaru, Aksi, Komedi, Horor, Sci-Fi, Drama*).
  - Pencarian dengan keyboard sentuh & chip pencarian populer.
  - Detail film/serial portrait lengkap dengan pemilih musim, daftar episode, dan pemeran.
  - **Video Player Sentuh**: otomatis masuk **Landscape Fullscreen** saat memutar (kembali ke Portrait saat *Back*), tombol **Rotate** manual, tap toggle kontrol, **double-tap kiri/kanan ±10 detik**, **Lock Screen** (kunci sentuhan), seekbar geser (*drag*), Aspect Ratio (*Fit, Zoom, Regang*), pemilih Subtitle, dan Auto-Next Episode.
- **Android TV & Google TV**:
  - **Floating sidebar kiri** yang ramah remote D-pad (Beranda, Pencarian, Lanjutkan Menonton, Film, Serial TV, Akun, Pengaturan, Tentang).
  - Hero Billboard dinamis, swimlane horizontal, dan kontrol player baris bawah penuh dukungan D-pad.

### Engine Direct v5.0.4 (Tanpa Server Backend VPS)
- **Direct-to-IDLIX & Auto-Mirror**: Terhubung langsung ke `https://z4.idlixku.com/` dengan migrasi otomatis domain lama, auto-deteksi redirect mirror, serta opsi ubah **Domain Mirror manual** di menu Pengaturan.
- **DNS-over-HTTPS (DoH) Bawaan**: Pilihan **Cloudflare** (default), **AdGuard**, **Google**, atau DNS **Sistem** untuk membantu melewati pemblokiran DNS ISP.
- **Sesi Persisten & Auto-Refresh 401**: Cookie sesi, `cf_clearance`, dan cookie perangkat (`did`) tersimpan lokal (`did` & `cf_clearance` tetap dipertahankan saat keluar), dilengkapi auto-refresh token saat HTTP 401 dan fingerprint `X-Client-Fp`.
- **Verifikasi Cloudflare Turnstile**: WebView interaktif ringan yang hanya muncul setelah countdown apabila diminta server — dapat langsung disentuh di layar HP atau dipilih di TV.
- **HLS Token Query Preserving & SubDL**: Otomatis menjaga parameter token CDN (`?t=...`) di sub-playlist dan segmen video, ditambah subtitle bawaan IDLIX serta fallback/pencarian subtitle alternatif dari **SubDL.com**.

---

## Unduh & Pasang

Unduh APK release terbaru yang sudah **ter-sign** dari [GitHub Releases](https://github.com/afirmansyah26-code/cinepixel/releases/latest):

- **File**: [`CinePixel-v1.0.3.apk`](https://github.com/afirmansyah26-code/cinepixel/releases/download/v1.0.3/CinePixel-v1.0.3.apk) (`4,16 MB`, Signed)
- **SHA-256**: `f6a1bbd6d3615e9807b3d0aa0d1212b1cb1e7c35d8397d082586530ab2b074bd`

### Dokumentasi Lengkap
- **[Panduan Instalasi (HP Android & Android TV)](PANDUAN_INSTALASI.md)** — cara pasang, izin *Sumber Tidak Dikenal*, dan FAQ/troubleshooting.
- **[Panduan Build & Release](PANDUAN_BUILD_RELEASE.md)** — build otomatis via GitHub Actions, setup GitHub Secrets keystore (dengan `keytool` atau `openssl`), dan build lokal di Windows/Android Studio.
- **[Catatan Rilis Terbaru](https://github.com/afirmansyah26-code/cinepixel/releases/latest)** — ringkasan rilis `v1.0.5`, tautan unduhan APK, dan checksum.
- **[Changelog](CHANGELOG.md)** — riwayat lengkap perubahan CinePixel dan riwayat upstream Pixel TV.

---

## Keamanan

File `local.properties`, keystore (`*.jks`, `*.p12`, `*.keystore`), sertifikat (`*.pem`, `*.key`), dan file `.env` sudah dilindungi oleh [`.gitignore`](.gitignore). Jangan pernah mengunggah password, akun pribadi, atau keystore ke repository.

---

## Kredit & Atribusi

**CinePixel** dikembangkan berdasarkan proyek sumber terbuka sebelumnya:

- **[PIXELTV-Android-Streaming](https://github.com/buildboxstudio/PIXELTV-Android-Streaming)** oleh **[Buildbox Studio](https://github.com/buildboxstudio)** ([@buildbox.studio](https://www.tiktok.com/@buildbox.studio)) — sebagai fondasi awal aplikasi Android TV native (tag `v5.0.2`) serta referensi arsitektur direct streaming `v5.0.4`.

Terima kasih kepada **Buildbox Studio** dan para kontributor sebelumnya atas karya dan fondasi proyeknya.

---

## Summary (English)

**CinePixel v1.0.3** is a **Hybrid single-APK** streaming app for both **Android Mobile (phones/tablets)** and **Android TV / Google TV**, built with Kotlin, Jetpack Compose (Material 3 + TV Material 3), and AndroidX Media3 ExoPlayer (~4.2 MB signed APK). Based on the direct **v5.0.4** architecture (no external VPS scraper required), it features built-in DNS-over-HTTPS (Cloudflare/AdGuard/Google/System), IDLIX account authentication with persistent cookies and 401 auto-refresh, an interactive Cloudflare Turnstile WebView dialog, HLS query-token preservation, and SubDL subtitle integration. v1.0.3 restores HLS playback on the `z4.idlixku.com` mirror (redeem body always includes `mode: "browser"`, legacy mirror URLs are auto-migrated, and IDLIX redeem requests are normalized to `{origin}/api/watch/session/redeem`). Forked from and credited to [buildboxstudio/PIXELTV-Android-Streaming](https://github.com/buildboxstudio/PIXELTV-Android-Streaming).
