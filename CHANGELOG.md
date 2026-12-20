# Changelog — CinePixel

Semua perubahan signifikan didokumentasikan di sini. Format mengikuti [Keep a Changelog](https://keepachangelog.com/id/1.1.0/).

> **Kredit Upstream**: CinePixel dimulai sebagai fork dari **[PIXELTV-Android-Streaming](https://github.com/buildboxstudio/PIXELTV-Android-Streaming)** oleh **Buildbox Studio** (basis tag `v5.0.2` dan referensi arsitektur direct `v5.0.4`). Riwayat versi `1.5.1` – `5.0.2` di bawah dipertahankan sebagai catatan upstream.

---

## [Unreleased]

### Diperbaiki
- **Claim pemutaran ditolak saat redeem** (`Invalid playback redemption` / `invalid-claim`): `ApiClient.json` kini memakai `explicitNulls = false` sehingga `ClaimRequest.verificationToken` yang bernilai null **tidak dikirim** sebagai `null` eksplisit. Field opsional yang dikirim sebagai null membuat server IDLIX menghasilkan claim yang tidak valid saat tahap redeem HLS.
- **Body redeem tanpa `mode`** (`Invalid playback redemption` HTTP 400): `RedeemRequest.mode` kini selalu diserialisasi (`@EncodeDefault(ALWAYS)`) sehingga body redeem berisi `{"claim":"...","mode":"browser"}` seperti situs resmi.
- **Domain mirror usang `z3.idlixku.com`**: default mirror diperbarui ke `https://z4.idlixku.com/`, `z3.idlixku.com` ditambahkan ke daftar host legacy agar URL tersimpan/diinput otomatis dimigrasikan, dan origin claim/redeem dinormalisasi ke origin aktif.
- **Normalisasi redeem URL**: claim IDLIX dengan `redeemUrl` relatif/absolut kini hanya diarahkan ke `{origin}/api/watch/session/redeem` (tanpa kandidat `/watch/session/redeem` yang 404 atau fallback `e2e.majorplay.net` yang menolak claim IDLIX); URL redeem eksternal tetap dipakai apa adanya.
- **HLS gagal diputar `ERROR_CODE_IO_BAD_HTTP_STATUS (HTTP 401)`**: token query (`?t=...&pm=browser`) dari master playlist kini ditempel juga ke playlist varian dan segmen di host CDN yang berbeda (`g5.*`, dll.), bukan hanya ke host master (`e2e.majorplay.net`). Sebelumnya segmen lintas-host dikirim tanpa token sehingga CDN menolak dengan `401 missing-token`; token juga diambil dari `encodedQuery` agar `%2F` tidak ter-decode.

---

## [1.0.0] — 2026-12-05 *(CinePixel — Rilis Pertama Hybrid Mobile & TV)*

### Ditambahkan
- **Dukungan Hybrid 1 APK (Android Mobile + Android TV)**: Deteksi otomatis perangkat TV vs Mobile saat runtime (`DeviceUtils.kt` / `LocalIsTv`).
- **UI Android Mobile (Material 3 Touch-First)** di `ui/mobile/`:
  - Bottom Navigation Bar 5 tab (*Beranda, Film, Serial, Cari, Akun*).
  - `MobileHomeScreen` dengan Hero Banner portrait, *Lanjutkan Menonton*, dan swimlane horizontal.
  - `MobileMoviesScreen` & `MobileSeriesScreen` dengan filter kategori chip dan grid poster 3 kolom.
  - `MobileSearchScreen` dengan `OutlinedTextField` IME search & chip pencarian populer.
  - `MobileDetailScreen` portrait dengan backdrop header, sinopsis, pemilih musim, daftar episode sentuh, dan daftar pemeran.
  - `MobileAccountScreen` menggabungkan Login Akun IDLIX, Riwayat Tontonan, pemilih DoH, Domain Mirror manual, dan SubDL API Key.
- **Kontrol Player Sentuh Mobile (`MobilePlayerControls.kt`)**:
  - Otomatis masuk **Landscape Fullscreen** saat memutar video dan kembali **Portrait** saat keluar (`BackHandler` + tombol **Rotate** manual).
  - Tap toggle overlay, **double-tap kiri/kanan ±10 detik**, tombol **Lock Screen** (kunci sentuhan), seekbar geser (*Slider*), Aspect Ratio (*Fit/Zoom/Regang*), dan panel pemilih Subtitle (`MobileSubtitlePickerModal`).
- **Engine Direct v5.0.4 (Tanpa Server Backend VPS)**:
  - Koneksi langsung ke `https://z3.idlixku.com/` dengan auto-migrasi host lama (`idlixku.com`, `z1`, `z2`, `streamapi.abdiworks.my.id`) dan auto-deteksi HTTP redirect mirror.
  - **DNS-over-HTTPS (DoH)** bawaan OkHttp (`okhttp-dnsoverhttps`): Cloudflare (default), AdGuard, Google, dan Sistem.
  - **Autentikasi Akun IDLIX**: `AuthApiService`, `AuthRepository`, `AccountViewModel`, `TvAccountScreen`, header `X-Client-Version: 1.9.0` & `X-Client-Fp` (SHA-256), dialog ganti sesi saat batas perangkat (`AUTH_DEVICE_LIMIT_REACHED`), auto-refresh HTTP 401 (`/api/auth/refresh?bootstrap=0` + penanganan `REFRESH_RACE`).
  - **CookieJar Persisten (`AuthCookieJar`)**: Menyimpan sesi akun serta mempertahankan cookie `did`, `cf_clearance`, dan `__cf_bm` saat logout.
  - **Verifikasi Cloudflare Turnstile (`TurnstileVerificationDialog`)**: WebView interaktif ringan pasca-countdown dengan sinkronisasi cookie dan JS bridge `IdlixTurnstile.onToken`.
  - **Normalisasi Redeem URL (`IdlixRepository.buildRedeemUrls`)**: Urutan kandidat `claim.redeemUrl` (termasuk normalisasi `/watch/` → `/api/watch/`) → `/api/watch/session/redeem` → fallback `https://e2e.majorplay.net/api/play` dengan payload `mode: "browser"`.
- **CI/CD GitHub Actions (`.github/workflows/build-android.yml`)**:
  - Menjalankan unit test (`testDebugUnitTest`), build Debug & Release APK, verifikasi signature via `apksigner verify`, upload Artifacts, serta **publikasi otomatis ke GitHub Releases** pada push tag `v*` atau `workflow_dispatch` (`publish_release`).
- **Unit Test**: Penambahan pengujian deserialisasi `PlayInfoResponse.verification`, `ClaimRequest.verificationToken`, `ApiErrorResponse`, dan normalisasi `buildRedeemUrls`.

### Diubah
- **Identitas & Branding**: Rebrand dari *Pixel TV* (`com.pixeltv.tv`) menjadi **CinePixel** (`com.cinepixel.app`, `versionCode = 1`, `versionName = "1.0.0"`), dilengkapi ikon adaptif vektor (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`) dan banner Android TV (`ic_cinepixel_banner.xml`).
- **Tema Warna**: Mengganti aksen ungu (`#5D3FD3`) menjadi **Cinema Dark Crimson** — latar Hitam OLED (`#0B0B0F`), Surface (`#16161D`), aksen Merah Crimson (`#E50914`) untuk Material 3 Mobile & TV Material 3.
- **Navigasi**: Menggunakan satu `NavHost` persisten untuk mencegah reset backstack saat berpindah ke layar Detail/Player; menambah menu **Akun** pada `TvNavDrawer`.
- **Pengaturan**: Mengganti menu *Backend API Server* menjadi **DNS-over-HTTPS (DoH)**, **Domain Mirror IDLIX**, dan **SubDL API Key**.
- **ProGuard/R8**: Menambahkan keep rules untuk `AuthCookieJar$StoredCookie` dan `@android.webkit.JavascriptInterface`.
- **Lokalisasi**: Melengkapi 134 string sinkron untuk English (`values`), Indonesia (`values-id`), dan alias lama (`values-in`).

### Dihapus
- Folder `Backend API/` (scraper Node.js + Fastify + Puppeteer VPS) dan workflow `.github/workflows/deploy-backend.yml` yang tidak lagi digunakan pada arsitektur direct v5.0.4.
- Aset root lama yang tidak terpakai (`logo  inside.png`, `new  icon.png`, `mipmap/ic_launcher.png`).

---

## Riwayat Upstream — PIXEL TV (`buildboxstudio/PIXELTV-Android-Streaming`)

### [5.0.2] — 2026-10-30
- **Total rewrite** dari WebView → native Compose TV (`com.pixeltv.tv`, versionCode 12)
- Kotlin 2.0.21, Compose BOM 2024.11.00, `androidx.tv.material3` 1.0.0, Media3 ExoPlayer 1.5.1
- Netflix-style UI: floating sidebar, hero billboard, swimlane horizontal
- Fitur: Lanjutkan Menonton, auto-next episode, skip intro, subtitle + SubDL, D-pad full support, bilingual (id/en)
- Backend API Fastify 5 + Puppeteer stealth + LRU cache + multi-provider registry

### [4.0.0 – 4.0.4] — 2026-10-24 s.d. 2026-10-25
- Perubahan `applicationId` `com.idlix.tv` → `com.pixeltv.tv`, label "Pixel TV"
- Penambahan `Backend API/`, workflow deploy, dokumentasi, dan perbaikan signing config

### [2.2.0] — 2026-06-09 *(akhir arsitektur WebView)*
- Tema Red/Black/Grey, perbaikan gesture handling, dukungan situs Nobargasi

### [2.1.0] — 2026-06-01
- Lapisan navigasi JS untuk Android TV remote

### [1.5.1] — 2026-05-13
- Rilis stabil awal
