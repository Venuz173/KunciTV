<p align="center">
  <img src="docs/banner.png" width="100%" alt="KunciTV: pengunci TV Android jarak jauh via Telegram">
</p>

<h1 align="center">KunciTV</h1>

<p align="center">
  <b>Kunci TV Android dari jauh lewat Telegram.</b><br>
  <sub>Kiosk lock · PIN lokal · pesan orang tua · timer 30/60m · jadwal tidur · jeda internet · multi-akun · cek update</sub>
</p>

<p align="center">
  <a href="https://github.com/Venuz173/KunciTV/releases/latest">
    <img src="https://img.shields.io/github/v/release/Venuz173/KunciTV?label=Download%20APK&style=for-the-badge&color=00C3E3&logo=android&logoColor=white" alt="Download APK">
  </a>
  <a href="https://github.com/Venuz173/KunciTV/actions/workflows/android.yml">
    <img src="https://github.com/Venuz173/KunciTV/actions/workflows/android.yml/badge.svg?branch=main" alt="Android CI">
  </a>
  <img src="https://img.shields.io/badge/Android_TV-6.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android TV 6.0+">
  <img src="https://img.shields.io/badge/Kotlin-1.9.22-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Telegram-Bot-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram Bot">
  <img src="https://img.shields.io/badge/License-MIT-E60012?style=for-the-badge" alt="MIT License">
</p>

---

## Apa ini?

**KunciTV** adalah aplikasi Android TV untuk orang tua agar TV bisa **dikunci penuh dari HP**
lewat bot Telegram, tanpa perlu berada di rumah.

Layar TV berubah menjadi tampilan kunci bertema **Nintendo Switch Neon** lengkap dengan jam,
nama & pesan orang tua, serta keypad PIN untuk remote. Anak tidak bisa masuk ke YouTube,
game, atau aplikasi lain sampai orang tua membukanya, baik lewat Telegram maupun PIN di remote.

Kalau TV mendukung **Device Owner**, kunci memakai **kiosk mode**: tombol Home mati dan
aplikasi tidak bisa dilepas. Kalau tidak, aplikasi tetap bekerja dengan **overlay +
guard loop** dan mengembalikan layar kunci setiap kali anak mencoba keluar.

---

## Fitur Utama

| Fitur | Keterangan |
|---|---|
| **Terkunci penuh** | Layar penuh, tombol Back diblokir, Home dikembalikan ke layar kunci. Kiosk total saat Device Owner aktif. |
| **Kontrol dari mana saja** | Bot Telegram long-polling. Tidak perlu IP publik, port forwarding, atau server sendiri. |
| **Nama & pesan orang tua** | Tampilkan nama orang tua dan pesan khusus di layar kunci TV (atur dari TV atau `/ortu` & `/pesan`). |
| **Timer & jadwal tidur** | Tombol cepat **Buka 30 / 60 menit** lalu terkunci otomatis, serta jadwal harian mis. `21:00-06:00`. |
| **Aplikasi diizinkan saat terkunci** | Izinkan aplikasi tertentu (mis. YouTube Kids / Quran TV) dibuka langsung dari layar kunci via `/izin` atau menu TV. Mendukung mode Device Owner (kiosk) maupun **tanpa Device Owner** (via Akses Penggunaan). |
| **Jeda internet (VPN lokal)** | Memutus internet aplikasi lain (30 menit atau seterusnya/TV offline) sementara bot tetap online. Konsisten ikut memblokir aplikasi yang diizinkan saat aktif. Bisa dinormalkan dari Telegram atau langsung di TV memakai PIN. |
| **PIN di remote** | Buka TV tanpa HP memakai D-pad atau tombol angka remote (PIN default awal `0000`). Salah 5x, jeda 30 detik. |
| **Multi-akun Telegram** | Bisa dihubungkan ke 2 akun atau lebih (mis. Ibu & Bapak) memakai `/pair KODE` yang sama. |
| **Cek update di aplikasi** | Periksa versi terbaru dari GitHub Releases dan unduh/pasang APK langsung dari TV (atau `/update`). |
| **Anti-uninstall & tahan reboot** | Saat Device Owner, KunciTV tidak bisa dilepas dari Setelan. Bot & status kunci pulih otomatis setelah reboot. |

---

## Pasang dalam 5 Menit

### 1. Buat bot Telegram

1. Buka **[@BotFather](https://t.me/BotFather)** lalu kirim `/newbot`.
2. Salin **token** (`123456789:AAH...`). Token ini akan dimasukkan ke aplikasi di TV.

### 2. Unduh & Pasang APK

Unduh **`KunciTV-1.3.0.apk`** langsung dari halaman **[GitHub Releases](https://github.com/Venuz173/KunciTV/releases/latest)**.

Aktifkan dulu **Opsi Pengembang -> Debugging ADB** di TV, lalu pasang lewat ADB:

```bash
adb connect 192.168.1.50:5555
adb install -r KunciTV-1.3.0.apk
```

Atau jalankan skrip otomatis (connect + install + Device Owner):

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup-tv.ps1 -TvIp 192.168.1.50
```

> Untuk build per commit, artifact `KunciTV-release-apk` dan `KunciTV-debug-apk` juga tersedia
> di tab **Actions**, atau di folder `dist/` setelah build lokal.

### 3. Device Owner (opsional, kunci maksimal)

TV harus **belum punya akun Google**. Kalau sudah ada, hapus akunnya sementara
(atau factory reset), lalu jalankan:

```bash
adb shell dpm set-device-owner id.kuncitv.tv/.admin.AdminReceiver
```

Setelah berhasil, akun Google boleh ditambahkan lagi. Cek status dengan `adb shell dpm list-owners`.

### 4. Siapkan di TV

Buka **KunciTV** -> isi token bot -> simpan **PIN** -> isi **Nama & Pesan Orang Tua** (opsional) -> aktifkan izin:

- **Admin Perangkat**
- **Overlay** (tampil di atas aplikasi lain)
- **Izin Akses Penggunaan** (opsional, untuk membuka **Aplikasi Diizinkan Saat Terkunci** tanpa Device Owner; jika menu tidak ada di TV bisa lewat `adb shell appops set id.kuncitv.tv GET_USAGE_STATS allow`)
- **Siapkan Izin VPN** (sekali saja, untuk fitur jeda internet)
- **Izin Ubah Setelan** (opsional, hanya untuk `/cerah`; lihat bagian Pemecahan Masalah jika menu tidak ada di TV)
- **Izin Notifikasi & Baterai Bebas** (opsional, agar layanan tidak dimatikan sistem)

### 5. Hubungkan Telegram

Kirim ke bot Anda:

```text
/pair 123456
```

Ganti `123456` dengan **Kode pairing** 6 angka yang tampil di TV. Panel kendali akan langsung muncul.
Untuk menambahkan HP kedua (mis. Ibu/Bapak), cukup kirim `/pair KODE` yang sama dari akun Telegram tersebut.

---

## Perintah Telegram

| Perintah | Fungsi |
|---|---|
| `/kunci` | Kunci TV sekarang |
| `/buka` | Buka kunci |
| `/buka 30` | Buka 30 menit, lalu terkunci lagi |
| `/buka 60` | Buka 60 menit, lalu terkunci lagi |
| `/status` | Status lengkap TV |
| `/vol 35` | Atur volume 0-100 |
| `/cerah 50` | Atur kecerahan 1-100 |
| `/internet off 30` | Jeda internet 30 menit |
| `/internet offline` | Jeda internet seterusnya (mode TV offline, tahan reboot) |
| `/internet on` | Kembalikan internet normal |
| `/ortu Ayah` | Atur nama orang tua di layar kunci (`/ortu off` untuk hapus) |
| `/pesan Waktunya tidur` | Atur pesan orang tua saat TV terkunci (`/pesan off` untuk hapus) |
| `/pin 2468` | Ganti PIN layar (4-8 angka) |
| `/jadwal 21:00-06:00` | Kunci otomatis tiap malam |
| `/jadwal off` | Matikan jadwal |
| `/apps` | Daftar aplikasi terpasang di TV |
| `/izin` | Pilih aplikasi yang diizinkan saat TV terkunci (`/izin reset` untuk hapus semua) |
| `/protect on\|off` | Cegah / izinkan uninstall (Device Owner) |
| `/update` | Cek versi terbaru KunciTV di GitHub Releases |
| `/akun` | Lihat daftar akun Telegram yang terhubung |
| `/kodebaru` | Ganti kode pairing 6 angka (kode lama hangus) |
| `/restart` | Mulai ulang layanan bot |
| `/unpair` | Lepas akun ini (`/unpair semua` untuk semua akun) |
| `/lepasowner konfirmasi` | Lepas Device Owner (darurat) |

Panel Telegram juga menyediakan tombol cepat: **Kunci Sekarang**, **Buka Kunci**, **Buka 30 Menit**,
**Buka 60 Menit**, **Jeda 30 Menit**, **Jeda Seterusnya**, **Internet Normal**, volume (`10%`, `20%`), kecerahan (`10%`, `50%`),
aplikasi, jadwal, matikan layar, dan bangunkan TV.

---

## Cara Kerja

```mermaid
flowchart LR
    P["HP (Telegram)"] -->|perintah| B["BotService<br/>long polling"]
    B --> G["Guard<br/>cek tiap 2 detik"]
    G --> L["LockActivity<br/>kiosk / overlay"]
    G --> V["NetGuard VPN<br/>jeda internet"]
    B --> S["Status & UpdateChecker<br/>info TV + GitHub Releases"]
```

- **BotService**: foreground service untuk long-polling Telegram dan loop penjaga (`Guard`).
- **LockActivity**: layar kunci penuh bertema Nintendo Switch Neon; masuk **LockTask/kiosk** saat Device Owner aktif.
- **NetGuard VPN**: VPN lokal yang membuang paket aplikasi lain sementara KunciTV dikecualikan agar bot tetap online. Saat dimatikan atau waktu habis, interface TUN langsung ditutup agar koneksi kembali normal.
- **UpdateChecker**: mengecek rilis terbaru dari GitHub Releases saat pengguna menekan **Cek Update** atau mengirim `/update`.
- **BootReceiver**: memulihkan bot dan status kunci setelah TV menyala ulang.

---

## Device Owner: Kenapa Perlu Hapus Akun?

`dpm set-device-owner` adalah perintah Android dengan hak sangat tinggi. Android hanya
mengizinkannya pada perangkat **tanpa akun**, untuk mencegah aplikasi membajak TV yang
sudah dipakai. Ini aturan sistem Android, bukan batasan KunciTV.

Cek apakah TV mendukung `device_admin`:

```bash
adb shell pm list features | findstr device_admin
```

Jika tidak tersedia, aplikasi otomatis berjalan dalam **mode overlay**: kunci tetap berfungsi,
hanya tombol Home bisa memperlihatkan launcher sekejap sebelum layar kunci muncul kembali.

---

## Build Sendiri

Prasyarat: **JDK 17**, Android SDK **Platform 34**, Build-Tools 34.

```bash
# Linux / macOS
./gradlew :app:assembleRelease

# Windows
.\gradlew.bat :app:assembleRelease
```

Atau lewat skrip Windows (hasil disalin ke `dist/`):

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1 -Release
```

APK release ditandatangani dengan debug key agar siap sideload. Untuk distribusi publik,
ganti `signingConfig` di `app/build.gradle.kts` dengan keystore Anda sendiri.

---

## Pemecahan Masalah

<details>
<summary><b>"Halaman Izin ubah setelan tidak tersedia di TV ini"</b></summary>

Sebagian besar firmware Android TV / Google TV memang tidak menyertakan menu
`ACTION_MANAGE_WRITE_SETTINGS`.

- Izin ini **hanya dipakai untuk fitur `/cerah` (kecerahan)**. Fitur kunci layar, PIN, bot
  Telegram, volume, jadwal tidur, jeda internet, dan blokir aplikasi tetap berjalan normal.
- Jika ingin mengaktifkannya lewat ADB:

```bash
adb shell appops set id.kuncitv.tv WRITE_SETTINGS allow
```

</details>

<details>
<summary><b>"App blocked to protect your device" saat instal APK</b></summary>

Ini peringatan **Google Play Protect** karena KunciTV meminta Aksesibilitas, Admin Perangkat,
Overlay, dan VPN.

1. **Dari dialog:** pilih **More details -> Install anyway**.
2. **Lewat ADB (paling disarankan):**

```bash
adb connect 192.168.1.50:5555
adb install -r KunciTV-1.2.5.apk
```

Jika muncul `INSTALL_FAILED_VERIFICATION_FAILURE`:

```bash
adb shell settings put global verifier_verify_adb_installs 0
```

Pada Android 13+, jika **Aksesibilitas** ditolak dengan pesan **Restricted setting**, buka
**Setelan -> Aplikasi -> KunciTV -> Allow restricted settings**, lalu aktifkan kembali.

</details>

<details>
<summary><b>Bot tidak membalas</b></summary>

- Pastikan TV online dan aplikasi menampilkan **Bot: online**.
- Periksa token tidak ada spasi atau salah salin.
- Jika mengganti token, lakukan pairing ulang (`/pair KODE`).
- Tekan **Simpan & Jalankan Bot** di TV atau restart TV.

</details>

<details>
<summary><b>Aksesibilitas tidak bisa dicentang / otomatis kembali Off</b></summary>

Pada Android TV 13/14+, APK yang dipasang lewat *sideload* (bukan ADB) terkena aturan
**Restricted Settings**, sehingga sakelar Aksesibilitas bisa otomatis kembali **Off**.

1. **Dari TV:** buka **Setelan -> Aplikasi -> KunciTV -> Izinkan setelan terbatas (Allow restricted settings)**, lalu aktifkan kembali Aksesibilitas.
2. **Atau lewat ADB (langsung aktif):**

```bash
adb connect 192.168.1.50:5555
adb shell appops set id.kuncitv.tv ACCESS_RESTRICTED_SETTINGS allow
adb shell settings put secure enabled_accessibility_services id.kuncitv.tv/id.kuncitv.tv.access.LockAccessibilityService
adb shell settings put secure accessibility_enabled 1
```

</details>

<details>
<summary><b>Kunci tidak muncul / bisa ditekan Home</b></summary>

- Aktifkan **Overlay**.
- Untuk kunci penuh (kiosk), aktifkan **Device Owner**.
- Aktifkan **Baterai Bebas** agar layanan tidak dihentikan sistem.

</details>

<details>
<summary><b>Fitur jeda internet tidak jalan</b></summary>

- Tekan **Siapkan Izin VPN** di aplikasi TV sekali.
- Sebagian firmware TV tidak mendukung VPN; fitur lain tetap berjalan normal.

</details>

<details>
<summary><b>Lupa PIN</b></summary>

Buka TV dari Telegram dengan `/buka`, lalu atur PIN baru lewat `/pin 1234`.
Untuk kondisi darurat: `/lepasowner konfirmasi`.

</details>

---

## Keamanan & Privasi

- Token bot adalah kunci kontrol TV; jangan bagikan screenshot yang memuat token.
- Bot hanya menerima perintah dari akun Telegram yang sudah **pairing** dengan kode 6 angka di TV (mendukung multi-akun, mis. Ibu & Bapak; gunakan `/kodebaru` untuk mengganti kode pairing kapan saja).
- PIN disimpan sebagai **hash SHA-256** secara lokal di perangkat.
- Aplikasi hanya terhubung ke `api.telegram.org` untuk bot, dan `api.github.com` saat Anda
  menekan **Cek Update** atau mengirim `/update`. Tidak ada server pihak ketiga.
- Admin Perangkat, Overlay, VPN, dan Device Owner hanya dipakai untuk fungsi
  kontrol orang tua yang dijelaskan di atas (tanpa izin Aksesibilitas).

---

## Kontribusi

Pull request dan issue sangat diterima:

```bash
git checkout -b fitur-baru
# ubah kode
git commit -m "Tambah fitur X"
git push origin fitur-baru
```

GitHub Actions otomatis menjalankan build + lint di setiap push/PR, dan otomatis membuat
GitHub Release + APK setiap kali tag `v*` di-push.

---

<p align="center">
  <sub>Dibuat untuk keluarga yang ingin TV kembali jadi tontonan bersama, bukan layar yang menyala sepanjang malam.</sub><br>
  <sub><b>KunciTV</b> · MIT License · 2026</sub>
</p>
