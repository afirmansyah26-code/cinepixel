# CinePixel — Hybrid Android Mobile & Android TV Streaming

Aplikasi streaming native **Hybrid 1 APK** untuk **Android Mobile (HP & Tablet)** dan **Android TV** yang dibangun dengan Kotlin, Jetpack Compose (Material 3 + TV Material 3), dan AndroidX Media3 (ExoPlayer) berbasis arsitektur direct **v5.0.4**.

- **Package ID**: `com.cinepixel.app`
- **Tema**: Cinema Dark — Hitam OLED (`#0B0B0F`) dengan aksen Merah Crimson (`#E50914`)
- **Kompatibilitas**: Android 8.0+ (`minSdk 26`, `targetSdk 35`) · Bilingual (Indonesia & English)

---

## Fitur Utama

- **Deteksi Otomatis Mobile vs Android TV**:
  - **Android Mobile**: Navigasi **Bottom Navigation 5 tab** (*Beranda, Film, Serial, Cari, Akun*), katalog grid 3 kolom dengan filter kategori, pencarian sentuh, detail portrait + daftar episode, serta pemutar video otomatis **Landscape Fullscreen** dengan kontrol sentuh (double-tap kiri/kanan ±10 detik, **Lock Screen**, tombol **Rotate**, seekbar geser, Aspect Ratio, dan pemilih Subtitle).
  - **Android TV**: Floating sidebar kiri + kontrol D-pad remote penuh + menu Akun & Pengaturan.
- **Arsitektur Direct v5.0.4 (Tanpa Server Backend VPS)**:
  - Terhubung langsung ke mirror IDLIX (`https://z3.idlixku.com/`) dengan auto-migrasi domain lama, auto-deteksi redirect mirror, dan opsi ganti **Domain Mirror manual** di Pengaturan.
  - **DNS-over-HTTPS (DoH)** bawaan: Cloudflare (default), AdGuard, Google, atau DNS Sistem.
  - **Login Akun IDLIX**: Mendukung login email/username, status sesi, perbarui sesi, keluar, auto-refresh HTTP 401, cookie perangkat persisten (`did` & `cf_clearance`), serta dialog ganti sesi saat batas perangkat tercapai (`AUTH_DEVICE_LIMIT_REACHED`).
  - **Verifikasi Cloudflare Turnstile**: WebView interaktif ringan yang muncul setelah countdown jika diminta server.
  - **HLS Token Query Preserving & SubDL**: Otomatis menjaga token `?t=...` pada sub-playlist & chunk video, serta pencarian subtitle alternatif dari SubDL.com.

---

## Build APK via GitHub Actions

Workflow otomatis tersedia di [`.github/workflows/build-android.yml`](.github/workflows/build-android.yml):

1. Push branch ke GitHub atau jalankan manual lewat tab **Actions → Build CinePixel APK → Run workflow**.
2. Workflow menjalankan unit test (`testDebugUnitTest`), lalu mem-build **`CinePixel-debug.apk`** dan **`CinePixel-release.apk`** serta mengunggahnya ke **Artifacts**.
3. Untuk menandatangani Release APK secara otomatis, tambahkan **GitHub Repository Secrets** berikut (opsional):
   - `ANDROID_KEYSTORE_BASE64` (isi file `.jks` dalam format Base64)
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`

## Build Lokal (Android Studio / Gradle)

Prasyarat: **JDK 21** dan **Android SDK (API 35)**.

```bash
./gradlew testDebugUnitTest assembleDebug
```
