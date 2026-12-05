# KunciTV — Pengunci TV Android Jarak Jauh via Telegram

Aplikasi Android TV untuk mengunci layar TV dari jauh lewat bot Telegram — seperti panel
“BotParental” di contoh, tapi khusus TV dan memakai **Device Owner / kiosk lock** supaya
anak tidak bisa kabur dengan tombol Home atau mencabut aplikasi.

Semua kontrol ada di Telegram: kunci, buka, buka 15/30 menit, jeda internet, volume,
kecerahan, jadwal tidur, blokir aplikasi, dan status TV lengkap.

![Layar kunci](docs/lock-screen.png)

---

## Fitur

| Fitur | Keterangan |
|---|---|
| 🔒 Kunci sekarang | Layar penuh “TV SEDANG DIKUNCI”, tidak bisa di-Back/Home saat Device Owner aktif |
| 🔓 Buka kunci | Dari Telegram atau PIN di TV |
| ⏳ Buka 15 / 30 menit | Terbuka sementara, lalu terkunci otomatis |
| 📶 Jeda internet | VPN lokal membuang semua trafik aplikasi lain; bot tetap online agar bisa dinyalakan lagi |
| 🔊 Volume & ☀️ kecerahan | Preset 20/50/80/100% dan 10/45/70/100% |
| 🌙 Jadwal tidur | Contoh `/jadwal 21:00-06:00` — TV terkunci tiap malam otomatis |
| 📱 Blokir aplikasi | `/block com.google.android.youtube.tv` — aplikasi langsung ditutup |
| 📊 Status lengkap | Online, daya, volume, layar, aksesibilitas, overlay, Device Owner, aplikasi yang sedang dibuka, IP, jam |
| 🛡 Anti-uninstall | Saat Device Owner, aplikasi tidak bisa dilepas dari Setelan |
| 🔑 PIN lokal | Buka layar kunci dari remote kalau HP tidak ada |
| 🔗 Pairing aman | Kode 6 angka tampil di TV; bot hanya mau diperintah dari chat yang sudah dipasangkan |

![Layar setup](docs/setup.png)

---

## Yang dibutuhkan

- TV Android / Android TV box dengan **Android 5.1+** (minSdk 23, targetSdk 34).
- HP dengan Telegram.
- Koneksi internet di TV.
- Untuk kunci maksimal: akses **ADB** ke TV (USB atau WiFi). Ini hanya sekali saat pemasangan.

APK siap pasang ada di `dist/KunciTV-1.0.0.apk` (dibuat dengan `scripts/build.ps1`).

---

## 1. Buat bot Telegram (2 menit)

1. Buka Telegram, cari **@BotFather**.
2. Kirim `/newbot`, ikuti instruksinya (nama bot + username unik).
3. Salin **token** yang diberikan, bentuknya seperti `123456789:AAH...`.
4. (Opsional) Kirim `/setcommands` ke BotFather untuk daftar perintah otomatis:

```
kunci - Kunci TV sekarang
buka - Buka kunci
status - Status lengkap TV
```

Token ini nanti dimasukkan ke aplikasi di TV.

---

## 2. Pasang APK di TV

### Cara A — lewat jaringan (paling praktis)

1. TV → **Setelan → Tentang** → ketuk **Build** 7× sampai muncul “Anda sekarang pengembang”.
2. TV → **Opsi Pengembang** → aktifkan **Debugging USB / ADB** (dan **Debugging jaringan** bila ada).
3. Cari **IP TV** di Setelan → Jaringan.
4. Dari laptop:

```powershell
adb connect 192.168.1.50:5555
adb install -r dist\KunciTV-1.0.0.apk
```

Atau jalankan:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup-tv.ps1 -TvIp 192.168.1.50
```

### Cara B — lewat USB

Colok kabel USB (TV mendukung USB debugging), lalu:

```bash
adb install -r dist/KunciTV-1.0.0.apk
```

Setelah terpasang, aplikasi **KunciTV** muncul di daftar aplikasi TV.

---

## 3. Aktifkan Device Owner (kunci paling kuat)

Device Owner membuat TV benar-benar terkunci: tombol Home diblokir, aplikasi tidak bisa
dilepas, dan layar kunci tidak bisa ditutup paksa.

**Syarat: TV belum punya akun Google.** Kalau sudah ada akun, lakukan **factory reset**
dulu (akun akan terhapus), lewati proses tambah akun, lalu ulangi langkah ini.

```bash
adb connect 192.168.1.50:5555
adb shell dpm set-device-owner id.kuncitv.tv/.admin.AdminReceiver
```

Cek berhasil:

```bash
adb shell dpm list-owners
```

Kalau berhasil, di aplikasi TV bagian **4. Device Owner** akan berubah menjadi ✅.

> Tidak mau factory reset? Lewati langkah ini. Kunci tetap berjalan lewat overlay +
> aksesibilitas, tapi anak masih bisa mencoba tombol Home atau reboot. Status akan
> menunjukkan “Belum Device Owner”.

---

## 4. Siapkan aplikasi di TV

Buka **KunciTV** di TV. Panel di layar punya bagian:

1. **Token Bot Telegram** — tempel token dari BotFather, tekan **Simpan & Jalankan Bot**.
2. **PIN Buka Layar** — isi 4–8 angka, tekan **Simpan PIN** (contoh `2468`).
3. **Izin di TV** — tekan semuanya sampai ✅:
   - **Admin Perangkat** → Aktifkan
   - **Aksesibilitas** → cari **KunciTV — Pengunci Layar** → aktifkan
   - **Overlay** → izinkan
   - **Izin Ubah Setelan** → izinkan (untuk kecerahan)
   - **Izin Notifikasi** (Android 13+)
   - **Siapkan Izin VPN** (sekali saja, untuk fitur jeda internet)
   - **Baterai Bebas** (opsional, agar layanan tidak dimatikan sistem)
4. **Device Owner** — lihat langkah 3.
5. **Uji Coba** — tekan **Kunci Sekarang** lalu **Buka Kunci**.

Catat **Kode pairing** 6 angka yang tampil di kartu status.

---

## 5. Hubungkan Telegram

Dari HP, buka bot yang tadi dibuat, lalu kirim:

```
/pair 123456
```

(ganti dengan kode di layar TV). Bot akan membalas panel kendali lengkap.

Kalau kode salah, ulangi. Kode hanya tampil di layar TV, jadi orang lain tidak bisa
membajak bot Anda.

---

## Cara pakai sehari-hari

Buka chat bot, tekan **/start** atau tombol **🔄 Cek Status**. Panel menampilkan kondisi TV
dan tombol:

```
🔒 Kunci Sekarang      🔓 Buka Kunci
⏳ Buka 15 Menit       ⏳ Buka 30 Menit
📶 Jeda Internet 30m   ✅ Internet Normal
🔊 20% 50% 80% 100%    ☀️ 10% 45% 70% 100%
🔄 Cek Status          🔑 Ganti PIN
📱 Aplikasi            🌙 Jadwal
🌙 Matikan Layar       📺 Bangunkan
```

### Perintah teks

```
/kunci                  kunci TV sekarang
/buka                   buka kunci
/buka 15                buka 15 menit, lalu terkunci lagi
/status                 status lengkap
/vol 35                 volume 35%
/cerah 50               kecerahan 50%
/internet off 30        jeda internet 30 menit (bot tetap online)
/internet on            internet normal
/pin 2468               ganti PIN layar
/jadwal 21:00-06:00     kunci otomatis tiap malam
/jadwal off             matikan jadwal
/apps                   daftar aplikasi + nama paket
/block com.pkg.app      blokir aplikasi
/unblock com.pkg.app    buka blokir
/protect on|off         cegah/bolehkan aplikasi dilepas
/restart                mulai ulang layanan bot
/unpair                 lepaskan TV dari chat ini
/lepasowner konfirmasi  lepas Device Owner (darurat)
```

### Kunci dari TV

Saat layar terkunci, tekan angka PIN di remote lalu **OK**. Salah 5× → tunggu 30 detik.
PIN juga bisa diganti lewat `/pin`.

---

## Cara kerjanya (singkat)

- **BotService** — foreground service yang long-polling ke Telegram dan menjalankan
  pengecekan tiap 2 detik (auto relock, jadwal, batas waktu internet).
- **LockActivity** — layar kunci penuh. Saat Device Owner, ia masuk **LockTask/kiosk**
  sehingga Home, Recents, dan notifikasi diblokir.
- **Accessibility Service** — mengetahui aplikasi yang sedang dibuka (untuk status),
  mengembalikan layar kunci ke depan, dan menutup aplikasi yang diblokir.
- **NetGuard VPN** — membuat VPN lokal yang membuang semua paket dari aplikasi lain.
  Aplikasi KunciTV sendiri dikecualikan, jadi bot tetap bisa dihubungi untuk
  menyalakan internet kembali. Jeda internet selalu berakhir otomatis.
- **BootReceiver** — menjalankan bot dan memulihkan status kunci setelah TV menyala ulang.
- **Device Owner** — mengizinkan kiosk lock, memblokir uninstall, dan memberi hak
  untuk kembali ke layar kunci dari background.

---

## Troubleshooting

**Bot tidak membalas**
- Pastikan TV online dan aplikasi menampilkan “Bot: online”.
- Cek token benar (tidak ada spasi).
- Coba `/restart` dari chat lain? Tidak bisa — gunakan tombol **Simpan & Jalankan Bot**
  di TV, atau cabut-colok TV.
- Jika token baru diganti, chat harus pairing ulang (`/pair KODE`).

**`dpm set-device-owner` gagal**
- “already some accounts” → factory reset TV, lewati akun Google, ulangi.
- “Not allowed ... already set” → TV sudah punya device owner lain; factory reset.
- “device does not have the android.software.device_admin feature” → TV/box ini memang
  tidak mendukung Device Owner. Gunakan mode overlay + aksesibilitas (tetap bisa
  mengunci; saat Home ditekan, launcher bisa terlihat sekejap lalu layar kunci kembali).
  Cek dengan: `adb shell pm list features | findstr device_admin`
- Pastikan package terpasang: `adb shell pm list packages | findstr kuncitv`.

**Kunci tidak muncul / bisa di-Home**
- Pastikan **Overlay** dan **Aksesibilitas** aktif.
- Untuk kunci penuh, aktifkan **Device Owner**.
- Beberapa TV mematikan aplikasi latar; aktifkan **Baterai Bebas**.
- Kalau TV tidak mendukung Device Owner, mode overlay tetap bekerja: saat Home
  ditekan, layar kunci akan muncul kembali dalam ±1 detik (butuh Overlay + Aksesibilitas).

**Fitur jeda internet tidak jalan**
- Tekan **Siapkan Izin VPN** di aplikasi TV sekali.
- Beberapa TV tidak punya dukungan VPN; fitur lain tetap jalan.

**Lupa PIN**
- Buka dari Telegram: `/buka`, lalu set PIN baru: `/pin 1234`.
- Atau `/lepasowner konfirmasi` (darurat) lalu pasang ulang.

**TV tidak bisa diakses ADB**
- Nyalakan **Debugging USB/jaringan**, pastikan satu jaringan dengan laptop.
- Untuk TV tanpa WiFi ADB, gunakan kabel USB A-A / USB debugging.

---

## Build dari source

Butuh:
- JDK 17
- Android SDK Platform 34 + Build-Tools 34
- Gradle wrapper sudah disertakan (Gradle 8.9)

```powershell
# Windows
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot"
.\gradlew.bat :app:assembleDebug
# APK: app\build\outputs\apk\debug\app-debug.apk

# atau otomatis + salin ke dist/
powershell -ExecutionPolicy Bypass -File scripts\build.ps1
```

`assembleRelease` juga menghasilkan APK yang ditandatangani dengan debug key agar bisa
langsung di-sideload. Untuk distribusi nyata, ganti `signingConfig` di
`app/build.gradle.kts` dengan keystore Anda sendiri.

### Struktur

```
app/src/main/java/id/kuncitv/tv/
  MainActivity.kt              setup + status di TV
  LockActivity.kt              layar kunci + PIN + kiosk
  Prefs.kt                     penyimpanan setelan
  BootReceiver.kt              autostart setelah reboot
  VpnConsentActivity.kt        izin VPN sekali
  core/BotController.kt        perintah & panel Telegram
  core/TelegramApi.kt          klien Bot API tanpa dependensi
  core/DeviceControl.kt        kunci, volume, kecerahan, owner
  core/Guard.kt                auto relock, jadwal, penjaga layar kunci
  core/Status.kt               teks status TV
  core/NetGuard.kt             pembatas internet
  service/BotService.kt        long-polling + guard loop
  service/NetGuardVpnService.kt
  access/LockAccessibilityService.kt
  admin/AdminReceiver.kt
scripts/
  build.ps1                    build + salin APK ke dist/
  setup-tv.ps1                 connect, install, set Device Owner
  make_icons.ps1               regenerate ikon & banner
```

---

## Catatan pengujian

- Build debug & release berhasil; `lintDebug` tanpa error.
- Diuji di emulator **Android TV API 34** (1920×1080): layar setup, kunci layar,
  buka dengan PIN, penjagaan Home lewat aksesibilitas + guard, blokir aplikasi,
  VPN pembatas internet (tun0 aktif, aplikasi KunciTV dikecualikan), dan pemulihan
  kunci setelah reboot.
- Emulator TV AOSP tidak punya fitur `android.software.device_admin`, jadi jalur
  Device Owner/kiosk tidak bisa diuji di sana. Di TV yang mendukung fitur tersebut,
  perintah `dpm set-device-owner` akan mengaktifkan kiosk.
- Debug build punya broadcast pengujian (`id.kuncitv.tv.DEBUG_*`), tidak ada di release.

---

## Catatan keamanan & etika

- Aplikasi ini untuk **orang tua mengawasi TV milik keluarga**, bukan untuk mengawasi
  perangkat orang lain tanpa izin.
- Token bot adalah kunci kontrol. Jangan bagikan screenshot berisi token.
- PIN disimpan sebagai hash SHA-256 di perangkat.
- Semua koneksi hanya ke `api.telegram.org`; tidak ada server pihak ketiga.
- `SYSTEM_ALERT_WINDOW`, aksesibilitas, admin perangkat, dan Device Owner adalah izin
  sensitif — semuanya hanya dipakai untuk fungsi kunci yang dijelaskan di atas.
