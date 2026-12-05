# Panduan Build & Release — CinePixel

Panduan ini menjelaskan dua cara mem-build APK **CinePixel** (`com.cinepixel.app`, Hybrid Android Mobile & Android TV):
1. **Via GitHub Actions (Direkomendasikan)** — otomatis tanpa perlu install JDK / Android SDK di komputer lokal.
2. **Build Lokal (Windows PowerShell / Android Studio)** — membutuhkan JDK 21 & Android SDK API 35.

---

## Bagian A — Build & Publish Otomatis via GitHub Actions (Direkomendasikan)

Workflow tersedia di [`.github/workflows/build-android.yml`](.github/workflows/build-android.yml).

### 1. Buat File Keystore Release (sekali saja)

Keystore adalah identitas permanen aplikasi. **Simpan backup file keystore dan password-nya di tempat aman** (password manager / cloud pribadi) dan **jangan pernah commit ke repo Git**.

**Cara 1 — Dengan `keytool` (jika sudah punya JDK / Android Studio):**
```bash
keytool -genkeypair -v \
  -keystore cinepixel-release.jks \
  -storetype PKCS12 \
  -keyalg RSA -keysize 2048 \
  -validity 10000 \
  -alias cinepixel
```

**Cara 2 — Tanpa JDK (pakai `openssl` di Git Bash Windows):**
Android Gradle Plugin & JDK 21 mendukung penuh keystore PKCS12 buatan OpenSSL:
```bash
openssl req -x509 -newkey rsa:2048 -keyout key.pem -out cert.pem -days 10000 -nodes -subj "/CN=CinePixel/O=CinePixel/C=ID"
openssl pkcs12 -export -in cert.pem -inkey key.pem -out cinepixel-release.jks -name cinepixel -certpbe AES-256-CBC -keypbe AES-256-CBC -macalg sha256
rm key.pem cert.pem
```

> File `*.jks`, `*.p12`, `*.keystore`, `*.pem`, dan `*.key` sudah otomatis diabaikan oleh [`.gitignore`](.gitignore).

### 2. Konversi Keystore ke Base64

Di **Windows PowerShell** (otomatis tersalin ke clipboard, 1 baris bersih):
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("cinepixel-release.jks")) | Set-Clipboard
```

Atau di **Linux / macOS / Git Bash**:
```bash
base64 -w 0 cinepixel-release.jks
```

### 3. Tambahkan 4 GitHub Repository Secrets

Buka **Settings → Secrets and variables → Actions → New repository secret** pada repository Anda (`https://github.com/afirmansyah26-code/cinepixel/settings/secrets/actions`):

| Name | Isi (Value) |
| :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | Seluruh teks Base64 dari Langkah 2 |
| `ANDROID_KEYSTORE_PASSWORD` | Password keystore |
| `ANDROID_KEY_ALIAS` | Alias key (contoh: `cinepixel`) |
| `ANDROID_KEY_PASSWORD` | Password key *(untuk PKCS12, samakan dengan `ANDROID_KEYSTORE_PASSWORD`)* |

> **Catatan**: Jika 4 secret di atas belum diisi, workflow tetap berhasil berjalan (`assembleDebug` menghasilkan APK debug yang bisa di-install, sedangkan `assembleRelease` menghasilkan APK unsigned). Jika sudah diisi, workflow otomatis menandatangani release APK dan memverifikasinya menggunakan `apksigner verify`.

### 4. Cara Memicu Build & Publikasi ke GitHub Releases

- **Otomatis saat push tag `v*`** *(publikasi langsung ke halaman Releases)*:
  ```bash
  git tag -a v1.0.1 -m "CinePixel v1.0.1"
  git push origin v1.0.1
  ```
- **Manual lewat browser**:
  Buka tab **Actions → Build CinePixel APK → Run workflow**:
  - Biarkan `Publish APK to GitHub Releases` tidak dicentang jika hanya ingin mengunduh dari **Artifacts**.
  - Centang **`Publish APK to GitHub Releases`** (dan opsional isi `release_tag`, default membaca `versionName` dari `app/build.gradle.kts`) untuk langsung mempublikasikan **`CinePixel-vX.Y.Z.apk`** + **`SHA256SUMS-release.txt`** ke tab **Releases**.

---

## Bagian B — Build Lokal (Windows PowerShell / Android Studio)

### 1. Prasyarat

| Kebutuhan | Keterangan |
| :--- | :--- |
| **JDK 21** | Wajib (`sourceCompatibility = VERSION_21`, `jvmTarget = "21"`) |
| **Android SDK** | `compileSdk = 35`, `build-tools 35.x` |
| **Gradle Wrapper** | Sudah disertakan (`./gradlew` / `.\gradlew.bat`) |

### 2. Konfigurasi `local.properties`

Buat/edit `local.properties` di root project (file ini diabaikan oleh `.gitignore`):

```properties
sdk.dir=C:/Users/NAMA_USER/AppData/Local/Android/Sdk
mirrorBaseUrl=https://z3.idlixku.com/

# Opsional — hanya diperlukan untuk signed release build
storeFile=E:/project/PIXELTV-Android-Streaming/cinepixel-release.jks
storePassword=PASSWORD_KEYSTORE_ANDA
keyAlias=cinepixel
keyPassword=PASSWORD_KEY_ANDA
```

*(Gunakan garis miring `/` untuk path di file `.properties`.)*

### 3. Jalankan Test & Build

```powershell
# Jalankan unit test
.\gradlew.bat testDebugUnitTest

# Build Debug APK (applicationId: com.cinepixel.app.debug)
.\gradlew.bat assembleDebug

# Build Release APK (R8 minified, applicationId: com.cinepixel.app)
.\gradlew.bat assembleRelease
```

**Lokasi output APK:**
- Debug: `app\build\outputs\apk\debug\app-debug.apk`
- Release: `app\build\outputs\apk\release\app-release.apk` *(atau `app-release-unsigned.apk` jika signing belum dikonfigurasi)*

### 4. Verifikasi Signature & Install via ADB

```powershell
# Verifikasi signature
apksigner verify --print-certs "app\build\outputs\apk\release\app-release.apk"

# Install ke HP Android (USB Debugging) atau Android TV (ADB Wi-Fi)
adb install -r "app\build\outputs\apk\release\app-release.apk"
```

---

## Menaikkan Versi Sebelum Rilis Baru

Ubah `versionCode` dan `versionName` di [`app/build.gradle.kts`](app/build.gradle.kts):

```kotlin
versionCode = 2       // naikkan +1 setiap rilis
versionName = "1.0.1" // versi tampilan & tag rilis
```

Saat ini: `versionCode = 1`, `versionName = "1.0.0"`.

---

## Troubleshooting

| Gejala | Penyebab & Solusi |
| :--- | :--- |
| `Unsupported class file major version` / `requires JVM target 21` | `JAVA_HOME` belum mengarah ke JDK 21. |
| `Keystore was tampered with, or password was incorrect` | Nilai `ANDROID_KEYSTORE_PASSWORD` / `storePassword` salah. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | APK di perangkat ditandatangani dengan keystore berbeda. Uninstall aplikasi lama dulu. |
| `CinePixel-release.apk` tidak bisa di-install (*App not installed*) | APK masih unsigned (pastikan 4 GitHub Secrets sudah terisi dan step `Verify release APK signature` lulus) atau versi sebelumnya beda signature. |
| Turnstile WebView tidak merespons di build Release | Pastikan rule `-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }` tetap ada di [`app/proguard-rules.pro`](app/proguard-rules.pro). |

---

## Kredit

Disadur dan dikembangkan dari panduan build upstream **[PIXELTV-Android-Streaming](https://github.com/buildboxstudio/PIXELTV-Android-Streaming)** oleh **Buildbox Studio**.
