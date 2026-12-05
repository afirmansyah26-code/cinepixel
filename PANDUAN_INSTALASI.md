# Panduan Instalasi — CinePixel (Android Mobile & Android TV)

**CinePixel** adalah aplikasi **Hybrid 1 APK** (`com.cinepixel.app`) — file APK yang sama dapat langsung dipasang di **HP/Tablet Android** maupun **Android TV / Google TV**, dan tampilannya otomatis menyesuaikan perangkat.

---

## Syarat Perangkat

- **Android Mobile**: HP atau Tablet Android **8.0 (Oreo / API 26)** atau lebih baru.
- **Android TV**: Smart TV, Google TV, atau TV Box (Mi TV Stick, Mi Box, Chromecast with Google TV, Realme TV Stick, Coocaa, TCL, Sony, Aqua, dll.) dengan **Android 8.0+** (API 26).
- **Koneksi Internet**: Wi-Fi atau data seluler.
- **Akun IDLIX (Gratis)**: Diperlukan untuk memutar film dan serial TV.

> **Unduh APK Terbaru**: Buka [GitHub Releases](https://github.com/afirmansyah26-code/cinepixel/releases/latest) dan unduh **`CinePixel-v1.0.0.apk`** (`~3,93 MB`, Signed).  
> Package ID `com.cinepixel.app` terpisah dari `com.pixeltv.tv` / `com.idlix.tv` / `com.streamtv.app`, sehingga **tidak bentrok** jika Pixel TV masih terpasang.

---

## A. Cara Pasang di Android Mobile (HP & Tablet)

1. Buka [GitHub Releases](https://github.com/afirmansyah26-code/cinepixel/releases/latest) langsung dari browser HP Anda (Chrome/Firefox).
2. Unduh file **`CinePixel-v1.0.0.apk`**.
3. Ketuk file APK yang sudah selesai diunduh (melalui notifikasi atau aplikasi *File Manager*).
4. Jika muncul permintaan izin **Sumber Tidak Dikenal** (*Install unknown apps*), klik **Setelan / Settings** → aktifkan **Izinkan dari sumber ini** untuk browser/File Manager Anda → kembali lalu tekan **Instal / Install**.
5. Buka **CinePixel**, pilih tab **Akun** (pojok kanan bawah), lalu masuk dengan akun IDLIX Anda.

### Tips Kontrol Player di HP
- **Putar video**: otomatis masuk mode **Landscape Fullscreen**; tekan *Back* untuk kembali ke Portrait.
- **Tap 1× di layar**: tampilkan / sembunyikan kontrol player.
- **Double-tap kiri / kanan**: mundur / maju **10 detik**.
- **Geser slider**: lompat langsung ke menit yang diinginkan.
- **Ikon Gembok (Lock)**: kunci layar agar tidak sengaja terpencet saat menonton.
- **Ikon Rotate**: ubah orientasi Portrait ↔ Landscape secara manual.
- **Tombol Fit / Zoom / Regang**: sesuaikan rasio tampilan video.
- **Tombol Subtitle**: pilih subtitle bawaan IDLIX atau cari & unduh subtitle alternatif dari **SubDL.com**.

---

## B. Cara Pasang di Android TV & Google TV

### 1. Aktifkan Izin "Sumber Tidak Dikenal" (sekali saja)

- **Google TV (Chromecast / Sony / TCL)**:
  1. Buka **Settings → System → About**.
  2. Tekan **OK** pada *Android TV OS Build* sebanyak **7 kali** hingga mode developer aktif.
  3. Kembali ke **Apps → Security & Restrictions → Install unknown apps**, aktifkan untuk File Manager / Downloader.
- **Android TV Standar (Mi TV Stick / Mi Box)**:
  1. Buka **Settings → Device Preferences → Security & Restrictions**.
  2. Aktifkan **Unknown Sources** untuk File Manager / Downloader.

### 2. Pilih Metode Transfer APK

- **Cara 1 — Via HP dengan *Send Files to TV* (Paling Praktis)**:
  1. Pasang **Send Files to TV** di HP dan TV (dari Play Store), pastikan keduanya di Wi-Fi yang sama.
  2. Di TV pilih **RECEIVE**; di HP pilih **SEND** lalu pilih `CinePixel-v1.0.0.apk`.
  3. Setelah terkirim, buka file APK di TV dan pilih **Install**.
- **Cara 2 — Via Flashdisk / USB**:
  1. Salin `CinePixel-v1.0.0.apk` ke flashdisk, colokkan ke TV.
  2. Buka *File Commander* / *AnExplorer* di TV → klik file APK → **Install**.
- **Cara 3 — Langsung dari TV via *Downloader by AFTVnews***:
  1. Pasang **Downloader** dari Play Store TV.
  2. Masukkan link unduhan APK dari halaman [GitHub Releases](https://github.com/afirmansyah26-code/cinepixel/releases/latest) → **Go** → **Install**.

### 3. Login Akun di TV
Buka **CinePixel**, arahkan D-pad ke **sidebar kiri → Akun**, lalu login menggunakan email/username dan kata sandi akun IDLIX Anda.

---

## Pertanyaan Umum & Troubleshooting

| Masalah | Solusi |
| :--- | :--- |
| **Peringatan "Diblokir oleh Play Protect"** | Ketuk **Detail selengkapnya → Tetap instal** (muncul karena APK dipasang langsung di luar Play Store). |
| **Katalog film kosong / gagal terhubung** | Kemungkinan domain diblokir DNS ISP. Buka **Akun** (Mobile) atau **Pengaturan** (TV), coba ganti **DNS-over-HTTPS (DoH)** antara **Cloudflare**, **AdGuard**, atau **Google**. |
| **Domain IDLIX berubah** | Aplikasi otomatis mengikuti redirect mirror. Jika belum berubah, masukkan URL mirror terbaru secara manual di **Domain Mirror IDLIX** → **Uji Koneksi** → **Simpan**. |
| **Muncul "Verifikasi Keamanan" saat putar video** | Selesaikan verifikasi Cloudflare Turnstile langsung di kotak yang muncul (cukup tap di HP atau klik di TV), pemutaran akan otomatis berlanjut. |
| **Batas perangkat tercapai saat login** | Pilih tombol **Ganti & Masuk** pada dialog konfirmasi untuk mengganti sesi perangkat sebelumnya. |
| **Subtitle Indonesia tidak muncul** | Buka tombol **Subtitle** di kontrol player → pilih **Cari Subtitle di SubDL** untuk mengunduh subtitle alternatif secara otomatis. |
| **Gagal update / *App not installed*** | Pastikan tidak menimpa versi `debug` (`com.cinepixel.app.debug` terpisah dari release) atau uninstall versi dengan signature berbeda terlebih dahulu. |

---

## Kredit

Disusun berdasarkan panduan instalasi upstream **[PIXELTV-Android-Streaming](https://github.com/buildboxstudio/PIXELTV-Android-Streaming)** oleh **Buildbox Studio** dan diperluas untuk dukungan Hybrid Android Mobile + Android TV.
