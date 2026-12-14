# Alarmatika

Aplikasi alarm Android native **100% offline** yang memastikan kamu benar-benar sadar sebelum suara alarm berhenti dengan menyelesaikan tantangan matematika bilangan bulat positif secara langsung di atas layar kunci.

Dirancang tanpa koneksi internet (`0` izin `INTERNET` maupun `ACCESS_NETWORK_STATE`), tanpa iklan, dan tanpa telemetri.

## Fitur Utama

### Tantangan Matematika & Keypad Khusus

- **Tiga tingkat kesulitan:**
  - **Mudah:** penjumlahan dan pengurangan angka `1` sampai `15`.
  - **Sedang:** penjumlahan/pengurangan 2 digit serta perkalian/pembagian bulat hingga `12 × 12`.
  - **Sulit:** operasi campuran 2 langkah serta perkalian/pembagian 2 digit.
- **Jawaban selalu bilangan bulat positif (`>= 1`):** bebas angka `0`, bilangan negatif, desimal, maupun pembagian nol (teruji fuzz test 30.000 soal).
- **Jumlah soal fleksibel:** `1` sampai `10` soal (default `3`), dengan penalti otomatis mengganti soal baru (anti-duplikat) setiap kali jawaban salah.
- **Keypad kustom AMOLED (`>= 64dp`):** tanpa memunculkan keyboard sistem (IME), hanya menyediakan digit `0–9`, Hapus, dan Konfirmasi.
- **Mode Tes Soal:** latihan langsung dari editor alarm tanpa membunyikan audio.

### Keandalan Alarm & Anti-Cheat

- **Penjadwalan akurat menembus Doze Mode:** menggunakan `AlarmManager.setAlarmClock()` serta `ForegroundService` (`mediaPlayback`) dan Full-Screen Intent di atas lockscreen.
- **Anti-Force-Close & Antrean Tabrakan:** sesi alarm aktif disimpan di Room (`active_alarm_sessions`); jika aplikasi ditutup dari Recent Apps (`onTaskRemoved`), alarm otomatis berbunyi ulang dalam 5 detik. Alarm yang berbunyi bersamaan diantrekan secara deterministik lewat `AlarmCollisionQueue`.
- **Proteksi Audio (`STREAM_ALARM`):** fade-in bertahap per alarm yang dapat dinyalakan/dimatikan (preset `10`, `20`, `30`, atau `60` detik, maupun langsung volume penuh), batas volume minimum (_volume floor_ `30%–100%`) yang menahan penurunan volume saat tantangan berjalan, tombol Back dan Volume Down diblokir, lalu volume asli perangkat dipulihkan setelah alarm selesai.
- **Snooze Terbatas & Auto-Timeout:** batas snooze `0–2x` dan penghentian otomatis setelah 15 menit (dicatat sebagai _Missed Alarm_) dengan timeout WakeLock keras.
- **Pemulihan Otomatis (`BootReceiver`):** menjadwalkan ulang seluruh alarm aktif setelah perangkat restart (`BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`), perubahan jam/zona waktu, atau update aplikasi.
- **Kesehatan Izin Android 8–15+:** layar pemeriksaan otomatis (`Exact Alarm`, `Full-Screen Intent`, `Notifikasi`, `Optimasi Baterai`) dengan pembaruan status saat kembali dari Pengaturan sistem dan panduan bypass baterai untuk berbagai merek OEM.

### Riwayat Bangun & Backup Lokal

- **Riwayat Bangun & Statistik Pribadi:** navigasi 2 tab (`Alarm` dan `Riwayat`) menampilkan total alarm berhasil diselesaikan, rata-rata durasi bangun, jumlah terlewat, serta daftar kronologis lengkap (durasi, jumlah salah, snooze, tingkat kesulitan).
- **Backup & Restore JSON Lokal (SAF):** ekspor dan impor konfigurasi alarm ke file `.json` lokal (`schemaVersion = 1`) tanpa cloud. Validasi ketat menolak file korup, versi skema tidak dikenal, nilai di luar rentang, atau ukuran > `1 MB` secara atomik tanpa merusak data alarm lama, lalu langsung menjadwalkan ulang alarm aktif hasil impor.

## Arsitektur & Stack Teknologi

- **Bahasa & UI:** Kotlin `2.1.0`, Jetpack Compose (Material 3 BOM `2024.12.01`), tema **AMOLED Obsidian + Warm Amber** dengan angka tabular (`tnum`) dan hierarki permukaan bersih.
- **Penyimpanan Lokal:** Room `2.6.1` (KSP, `exportSchema = true`, migrasi eksplisit `v1 -> v2 -> v3`).
- **Dependency Injection & Async:** Hilt `2.54`, Kotlin Coroutines & Flow.
- **Serialisasi Backup:** `kotlinx.serialization` JSON `1.7.3`.
- **Kompatibilitas SDK:** `minSdk = 26` (Android 8.0), `targetSdk = 35` (Android 15), teruji berjalan di perangkat fisik hingga Android 16 (API 36).

### Struktur Modul Utama

```text
app/src/main/java/com/alarmatika/app/
├── domain/        # Model domain, MathQuestionGenerator, NextTriggerCalculator, SnoozePolicy, BackupModels
├── data/          # Room DB (v1->v2->v3), DAO, Entity, Repository, LocalBackupManager
├── system/        # AlarmScheduler, AlarmReceiver, BootReceiver, AlarmRingingService,
│                  # AlarmSessionPolicy, AudioFadeController, VolumeFloorEnforcer, AutoTimeoutWatcher, PermissionInspector
└── ui/            # Theme tokens, AlarmList, AlarmEditor, AlarmChallengeActivity,
                   # TestChallengeModal, HistoryScreen, PermissionHealthScreen, BackupScreen
```

## Build, Pengujian & Instalasi

### Prasyarat

- JDK 21 (Eclipse Temurin / Adoptium)
- Android SDK (API 35)

### Menjalankan Unit Test & Build APK

```bash
# Jalankan seluruh unit test (55 test di 15 suite, termasuk fuzz test 30.000 soal & MigrationTestHelper v1->v2->v3)
./gradlew testDebugUnitTest --no-daemon

# Build APK Debug
./gradlew assembleDebug --no-daemon
```

Output APK berada di `app/build/outputs/apk/debug/app-debug.apk`.

### Install ke Perangkat Android via ADB

```bash
# Install baru atau upgrade sideload tanpa menghapus database lokal Room
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Uji Doze Mode (Opsional)

```bash
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle

# Kembalikan ke kondisi normal setelah pengujian
adb shell dumpsys deviceidle unforce
adb shell dumpsys battery reset
```

## Privasi & Izin Perangkat

Alarmatika **tidak mendeklarasikan izin `INTERNET` maupun `ACCESS_NETWORK_STATE`**. Seluruh data alarm, riwayat bangun, dan file backup JSON disimpan sepenuhnya secara lokal di perangkat pengguna.
