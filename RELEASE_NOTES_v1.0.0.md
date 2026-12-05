# Release Notes — CinePixel v1.0.0

> **Tanggal**: 5 Desember 2026  
> **Package ID**: `com.cinepixel.app`  
> **minSdk**: 26 (Android 8.0)  
> **targetSdk**: 35 (Android 15)  
> **Version Code**: 1  
> **Ukuran APK**: 3,93 MB (Signed, R8 Minified)  
> **APK SHA-256**: `4b9c392eb167736f9e2467e4e2dcd15452c9693561fee987052fc61ae3db5b25`  
> **Signing Cert SHA-256**: `30:7A:BD:93:0C:D7:E3:3D:34:98:E7:16:79:6A:71:17:42:1F:88:99:E4:1D:2D:DE:3E:95:21:EF:30:76:35:A7`

---

## Unduhan

- **[`CinePixel-v1.0.0.apk`](https://github.com/afirmansyah26-code/cinepixel/releases/download/v1.0.0/CinePixel-v1.0.0.apk)** (`3,93 MB`, Signed — untuk HP Android & Android TV)
- **[`SHA256SUMS-release.txt`](https://github.com/afirmansyah26-code/cinepixel/releases/download/v1.0.0/SHA256SUMS-release.txt)**

---

## Ringkasan Rilis

**CinePixel v1.0.0** adalah rilis perdana **Hybrid 1 APK** yang menghadirkan dukungan penuh **Android Mobile (HP & Tablet)** sekaligus mempertahankan pengalaman **Android TV / Google TV**, dengan tema baru **Cinema Dark Crimson** (`#E50914` di atas Hitam OLED `#0B0B0F`) dan engine direct streaming berbasis arsitektur **v5.0.4**.

### Sorotan Utama

- **Hybrid Mobile + TV dalam 1 APK**: Deteksi otomatis perangkat saat aplikasi dibuka.
- **UI Android Mobile Native (Material 3)**:
  - Bottom Navigation 5 tab (*Beranda, Film, Serial, Cari, Akun*).
  - Hero Banner portrait, horizontal swimlane, dan katalog grid 3 kolom dengan filter kategori.
  - Pencarian keyboard sentuh, detail film/serial portrait + pemilih musim & daftar episode.
- **Video Player Sentuh (Media3 ExoPlayer)**:
  - Otomatis **Landscape Fullscreen** saat memutar video, kembali Portrait saat *Back*, plus tombol **Rotate** manual.
  - Double-tap kiri/kanan **±10 detik**, **Lock Screen**, seekbar geser (*drag*), Aspect Ratio (*Fit, Zoom, Regang*), subtitle bawaan + **SubDL.com**, dan Auto-Next Episode.
- **Engine Direct v5.0.4 (Tanpa Server Backend VPS)**:
  - Terhubung langsung ke `https://z3.idlixku.com/` + auto-deteksi redirect mirror + opsi ganti Domain Mirror manual.
  - **DNS-over-HTTPS (DoH)** bawaan: Cloudflare (default), AdGuard, Google, atau Sistem.
  - **Login Akun IDLIX**: sesi persisten (`did` & `cf_clearance` tetap terjaga saat logout), auto-refresh HTTP 401, dan dialog ganti sesi saat batas perangkat (`AUTH_DEVICE_LIMIT_REACHED`).
  - **Verifikasi Cloudflare Turnstile**: WebView interaktif ringan pasca-countdown.
  - **Normalisasi Redeem & HLS Token Query Preserving (`?t=...`)**.
- **Tema & Identitas Baru**: Nama **CinePixel**, package ID `com.cinepixel.app` (tidak bentrok dengan Pixel TV), serta ikon adaptif & banner TV vektor baru.

---

## Catatan Pemasangan

- **Login akun IDLIX (gratis)** melalui menu **Akun** sebelum memutar film atau serial TV.
- Lihat panduan lengkap di [PANDUAN_INSTALASI.md](PANDUAN_INSTALASI.md).

---

## Kredit

Dikembangkan berdasarkan **[PIXELTV-Android-Streaming](https://github.com/buildboxstudio/PIXELTV-Android-Streaming)** oleh **[Buildbox Studio](https://github.com/buildboxstudio)**.
