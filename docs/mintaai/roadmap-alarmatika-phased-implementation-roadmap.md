---
id: spc_01M9QM00RYT6CWAK0B3AJRP6C8
title: "Alarmatika — Phased Implementation Roadmap"
type: roadmap
version: 1
status: approved
updated: 2026-12-13T11:53:15.843Z
---
# Peta Jalan Implementasi Bertahap (Phased Implementation Roadmap): Alarmatika

**Proyek:** Alarmatika (`alarmatika`)  
**Target Platform:** Native Android (`minSdk = 26`, `targetSdk = 35`) — Kotlin, Jetpack Compose, Room DB  
**Distribusi:** Sideload APK pribadi via Android Studio / ADB (dengan *local signing keystore* agar upgrade mempertahankan data Room)

---

## 1. Ringkasan Fase & Alur Dependensi

Implementasi dibagi menjadi **3 fase berurutan** dengan *Verification Gate* ketat di akhir tiap fase agar aplikasi sudah dapat diuji secara nyata di perangkat pribadi sejak akhir Fase 1 dan siap digunakan harian secara andal setelah Fase 2.

```mermaid
flowchart LR
    F1["Fase 1: Core Alarm & Math Engine (v0.1-alpha)"] --> VG1{"Gate VG-1: Fuzz Test + Alarm & Keypad E2E"}
    VG1 --> F2["Fase 2: Anti-Cheat, Reboot & Audio Polish (v1.0-personal)"]
    F2 --> VG2{"Gate VG-2: Doze, Force-Close, Volume & Reboot"}
    VG2 --> F3["Fase 3: Riwayat Bangun & Backup JSON (v1.1-personal)"]
    F3 --> VG3{"Gate VG-3: Room v1->v2 & SAF JSON Restore"}
```

| Fase | Fokus Utama | Versi Target | Status Kelayakan Pakai |
|---|---|---|---|
| **Fase 1** | Struktur Compose + Room, CRUD Alarm, `MathQuestionGenerator`, `AlarmManager`, Layar Tantangan & Tes Soal | `v0.1-alpha` | Prototipe fungsional end-to-end (uji internal) |
| **Fase 2** | Anti-Cheat, Audio Fade-In 30d + Volume Floor, Timeout 15m, Snooze 0–2x, Reboot Recovery, Layar Cek Izin | `v1.0-personal` | **Siap pakai harian di perangkat utama** |
| **Fase 3** | Migrasi Room v2, Pencatatan & Layar Riwayat Bangun, Export/Import Backup Lokal JSON (SAF) | `v1.1-personal` | Fitur pelengkap jangka panjang & portabilitas data |

---

## 2. Fase 1 — Core Alarm & Math Engine (`v0.1-alpha`)

**Tujuan Fase:** Menghasilkan aplikasi Android offline yang sudah dapat membuat alarm berulang, membunyikan alarm tepat waktu di atas lockscreen, dan hanya mematikan alarm setelah soal matematika selesai dijawab lewat keypad angka kustom besar.

### Milestone & Dependensi

| ID | Milestone | Rincian Pekerjaan | Dependensi |
|---|---|---|---|
| **M1.1** | **Fondasi Proyek, Tema M3 Dark-First & Room v1** | Setup Gradle (`minSdk 26`, `targetSdk 35`, Compose BOM, Room KSP, Hilt, Edge-to-Edge), konfigurasi palet **Material 3 Dark-first (AMOLED)**, pembuatan `AlarmEntity`, `AlarmDao`, `AlarmatikaDatabase (v1)`, dan `AlarmRepository`. | — |
| **M1.2** | **Domain Math Engine & Kalkulator Jadwal** | Implementasi pure Kotlin `MathQuestionGenerator` (3 level: `MUDAH` 1–15 `+,-`, `SEDANG` 2 digit `+,-` & `×,÷` bulat `<= 12×12`, `SULIT` campuran 2 langkah / 2 digit × 1–2 digit; hasil selalu bulat positif `>= 1`), `NextTriggerCalculator`, serta suite unit test & *fuzz test* 10.000 iterasi/level. | M1.1 |
| **M1.3** | **Layar Daftar Alarm, Editor & Tombol Tes Soal** | Implementasi `AlarmListScreen` (daftar, countdown, toggle switch, hapus + undo), `AlarmEditorScreen` (time picker, chip hari Senin–Minggu, label, level kesulitan, jumlah soal default 3, pemilih nada lokal & getar), serta modal **`Tes Soal`** untuk pratinjau keypad & tingkat kesulitan. | M1.1, M1.2 |
| **M1.4** | **Penjadwalan Exact Alarm & Layar Tantangan Lockscreen** | Implementasi `AndroidAlarmScheduler` (`setAlarmClock()`), `AlarmReceiver`, dasar `AlarmRingingService` (Foreground Service + `MediaPlayer` `USAGE_ALARM` + `VibrationEffect` + `WakeLock`), dan `AlarmChallengeActivity` (AMOLED `#000000`, `showWhenLocked`, keypad kustom `0–9`/`⌫`/`✓`, progres `k/N`, jawaban salah -> ganti soal baru). | M1.2, M1.3 |

### Verification Gate 1 (`VG-1`)
- `MathQuestionGeneratorTest` lulus 30.000 soal uji (10.000 per level) dengan **0** hasil `<= 0`, **0** pembagian desimal/bagi nol, dan **0** duplikasi soal berturut-turut.
- `NextTriggerCalculatorTest` lulus untuk *one-shot*, pengulangan multi-hari, dan pergantian akhir pekan.
- Uji fisik/emulator: alarm dibuat, dijadwalkan 2 menit ke depan, layar dikunci -> alarm berbunyi tepat waktu, `AlarmChallengeActivity` muncul di atas lockscreen, jawaban salah mengganti soal, dan jawaban benar terakhir menghentikan audio/getar sepenuhnya.
- Verifikasi tombol **Tes Soal** bekerja tanpa audio alarm.

### Definition of Done — Fase 1
- Seluruh persyaratan `FR-01` s.d. `FR-08` terimplementasi dan lolos pengujian manual + unit test.
- Tidak ada izin `INTERNET` pada `AndroidManifest.xml`.
- APK debug terpasang bersih via Android Studio/ADB pada perangkat uji tanpa crash.

---

## 3. Fase 2 — Anti-Cheat, Reboot & Audio Polish (`v1.0-personal`)

**Tujuan Fase:** Mengubah prototipe menjadi aplikasi alarm harian yang tangguh terhadap *sleep inertia*, pembatasan Android 12–15, *Doze mode*, *force-close*, dan reboot perangkat.

### Milestone & Dependensi

| ID | Milestone | Rincian Pekerjaan | Dependensi |
|---|---|---|---|
| **M2.1** | **Persistensi Sesi Aktif & Proteksi Anti-Force-Close** | Menambahkan `ActiveAlarmSessionEntity` & `ActiveSessionRepository`, memblokir tombol *Back* di `AlarmChallengeActivity`, menangani `onTaskRemoved` dengan `scheduleRetrigger(5_000L)` sambil mempertahankan `solvedCount` & `snoozeCountUsed`, serta penanganan antrean benturan 2 alarm pada menit sama. | M1.4 |
| **M2.2** | **Audio Fade-In 30d, Volume Floor & Timeout 15 Menit** | Implementasi `AudioFadeController` (fade-in halus 30 detik + fallback audio otomatis bila URI lokal gagal), `VolumeFloorEnforcer` (mengunci batas minimum `STREAM_ALARM` dan memulihkan volume awal seusai alarm), serta `AutoTimeoutWatcher` (auto-stop 15 menit -> notifikasi **Missed Alarm** + lepas `WakeLock`). | M2.1 |
| **M2.3** | **Kebijakan Snooze Opsional (0–2x) & Pemulihan Reboot** | Implementasi konfigurasi Snooze per alarm (`Mati`, `Maks 1x`, `Maks 2x`, durasi snooze), visibilitas dinamis tombol Snooze di layar tantangan, serta `BootReceiver` (`BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`) untuk rekonsiliasi otomatis jadwal & pemulihan sesi terputus. | M2.1, M2.2 |
| **M2.4** | **Layar Pengecekan Izin Android 8–15 & Panduan OEM** | Implementasi `PermissionInspector` (Exact Alarm API 31+, Full-Screen Intent API 34+, Notifications API 33+, Battery Optimization), `PermissionHealthScreen` dengan tombol pintasan Settings langsung, akordeon panduan bypass Battery Optimization OEM, dan banner peringatan kondisional di `AlarmListScreen`. | M1.3, M2.3 |

### Verification Gate 2 (`VG-2`)
- **Uji Doze Mode:** `adb shell dumpsys deviceidle force-idle` -> alarm tetap berbunyi dengan deviasi `< 5 detik`.
- **Uji Audio & Volume:** Volume naik bertahap selama 30 detik; menekan *Volume Down* tidak menurunkan volume di bawah floor; setelah selesai, volume alarm perangkat kembali normal.
- **Uji Anti-Cheat:** Tombol *Back* diblokir; menyapu app dari *Recent Apps* memicu *re-trigger* dalam `<= 10 detik` tanpa me-reset sisa soal/snooze.
- **Uji Batas Waktu:** Alarm didiamkan 15 menit -> berhenti otomatis, `WakeLock` terlepas (`dumpsys power`), dan notifikasi *Missed Alarm* muncul.
- **Uji Reboot:** `adb reboot` -> seluruh alarm aktif terdaftar kembali otomatis di `dumpsys alarm`.
- **Uji Izin Android 14/15:** Pencabutan izin di Settings langsung terdeteksi oleh banner dan `PermissionHealthScreen`.

### Definition of Done — Fase 2
- Seluruh persyaratan `FR-09` s.d. `FR-14` serta `NFR-01` s.d. `NFR-08` terpenuhi.
- Build **Release APK** tertandatangani dengan keystore lokal pribadi lolos instalasi sideload dan uji pemakaian harian minimal 3 hari berturut-turut tanpa gagal bunyi.

---

## 4. Fase 3 — Riwayat Bangun & Backup Lokal JSON (`v1.1-personal`)

**Tujuan Fase:** Memberikan visibilitas konsistensi bangun pribadi dan kemampuan mencadangkan/memindahkan seluruh konfigurasi alarm secara 100% offline.

### Milestone & Dependensi

| ID | Milestone | Rincian Pekerjaan | Dependensi |
|---|---|---|---|
| **M3.1** | **Migrasi Room v1 -> v2 & Logger Riwayat Bangun** | Membuat `WakeUpHistoryEntity`, `WakeUpHistoryDao`, skrip eksplisit `Migration(1, 2)` dengan ekspor skema Room, serta integrasi pencatatan otomatis di `AlarmRingingService` saat sesi berakhir (`DISMISSED` atau `MISSED`). | M2.2, M2.3 |
| **M3.2** | **Layar Riwayat Bangun & Ringkasan Pribadi** | Menambahkan tab navigasi `Riwayat` (`HistoryScreen`) yang menampilkan kartu statistik ringkas (Total Bangun, Rata-rata Durasi, Missed Alarm) dan daftar log kronologis beserta badge status & jumlah salah. | M3.1 |
| **M3.3** | **Export & Import Backup Lokal JSON (SAF)** | Implementasi `LocalBackupManager` dengan `kotlinx.serialization` (`schemaVersion = 1`), integrasi SAF (`ACTION_CREATE_DOCUMENT` & `ACTION_OPEN_DOCUMENT`), validasi skema ketat (*all-or-nothing*), dialog konfirmasi import, dan auto-reschedule seluruh alarm aktif hasil import. | M3.1 |

### Verification Gate 3 (`VG-3`)
- `MigrationTestHelper` memverifikasi upgrade Room `v1 -> v2` mempertahankan 100% data tabel `alarms` tanpa crash.
- Sesi alarm *Dismissed* dan *Missed* masing-masing tercatat akurat di layar Riwayat.
- Uji *round-trip* Export JSON -> hapus semua alarm -> Import JSON memulihkan seluruh konfigurasi dan menjadwalkan ulang di `AlarmManager`.
- Uji file JSON rusak / versi tidak valid ditolak dengan pesan error jelas tanpa merusak data yang ada.

### Definition of Done — Fase 3
- Seluruh persyaratan `FR-15` dan `FR-16` selesai beserta unit test validator JSON dan tes migrasi Room.
- Upgrade sideload `v1.0-personal -> v1.1-personal` menggunakan `adb install -r` berhasil tanpa kehilangan data alarm sebelumnya.

---

## 5. Alur Build & Distribusi Sideload Pribadi

1. **Signing Keystore Lokal:** Buat satu keystore release pribadi (`alarmatika-release.jks`, disimpan aman di luar repository Git) agar setiap pembaruan versi (`v0.1` -> `v1.0` -> `v1.1`) memiliki tanda tangan identik dan dapat dipasang menimpa versi lama (`adb install -r`) tanpa menghapus Room DB.
2. **Konfigurasi Release Build:** Aktifkan `isMinifyEnabled = true` (R8) dengan aturan keep yang tepat untuk entitas Room dan DTO `kotlinx.serialization`.
3. **Alur Instalasi ke Perangkat:**
   - Build APK via `./gradlew assembleRelease` (atau langsung dari Android Studio).
   - Jalankan `./gradlew testDebugUnitTest` sebelum memasang ke perangkat.
   - Pasang via `adb install -r app/build/outputs/apk/release/app-release.apk`.

---

## 6. Kriteria Selesai Global (Global Definition of Done)

Setiap milestone dianggap **Selesai (Done)** hanya jika seluruh poin berikut terpenuhi:
- [ ] Kode terkompilasi bersih pada `compileSdk = 35` / `minSdk = 26` tanpa *warning* API deprecated kritis.
- [ ] Seluruh unit test JVM (`./gradlew testDebugUnitTest`) dan tes terkait milestone lulus 100%.
- [ ] Tidak ada izin `INTERNET` atau dependensi jaringan yang masuk ke manifest maupun Gradle.
- [ ] Antarmuka mematuhi tema Material 3 Dark-first, *Edge-to-Edge safe insets*, dan target sentuh minimal (`64dp` untuk keypad, `48dp` untuk kontrol umum).
- [ ] Seluruh resource sensitif (`WakeLock`, `MediaPlayer`, `Vibrator`, `ContentObserver`) diverifikasi terlepas bersih saat sesi berakhir.
- [ ] Skenario verifikasi perangkat nyata pada *Verification Gate* fase terkait telah dijalankan dan tercatat lolos.
