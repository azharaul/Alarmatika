---
id: spc_01M9QM00KPTVR4B7H7598W9V00
title: "Alarmatika — Technical Design Specification"
type: tech_spec
version: 1
status: approved
updated: 2026-12-13T11:53:15.674Z
---
# Spesifikasi Desain Teknis (Technical Design Specification): Alarmatika

**Proyek:** Alarmatika (`alarmatika`)  
**Platform & SDK:** Native Android (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`)  
**Tech Stack:** Kotlin 2.x, Jetpack Compose (Material 3), Room (KSP), Hilt DI, Coroutines/Flow, `kotlinx.serialization`

---

## 1. Konfigurasi Build & Struktur Paket

### 1.1 Dependensi Utama
- **UI:** Jetpack Compose BOM, Material 3, Navigation Compose, `androidx.activity:activity-compose` (Edge-to-Edge).
- **Data & Serialisasi:** Room (`room-runtime`, `room-ktx`, `room-compiler` via KSP), `kotlinx-serialization-json` (Fase 3 backup JSON).
- **Concurrency & DI:** Kotlin Coroutines Android, Hilt (`hilt-android`, `hilt-navigation-compose`).
- **Testing:** JUnit 4/5, `kotlinx-coroutines-test`, Truth/AssertJ, Room Testing (`MigrationTestHelper`), Compose UI Test (`ui-test-junit4`).
- **Offline Guarantee:** Tidak ada dependensi HTTP client (tanpa Retrofit/OkHttp/Ktor) dan tanpa izin `INTERNET` pada `AndroidManifest.xml`.

### 1.2 Struktur Paket (`com.alarmatika.app`)
- `domain/model` — Model domain murni (`Alarm`, `DifficultyLevel`, `MathQuestion`, `ActiveAlarmSession`, `WakeUpHistory`).
- `domain/math` — `MathQuestionGenerator` (pure Kotlin, teruji *fuzz test*).
- `domain/scheduler` — `NextTriggerCalculator`, kontrak interface `AlarmScheduler`.
- `domain/usecase` — `SaveAlarmUseCase`, `ToggleAlarmUseCase`, `DeleteAlarmUseCase`, `RescheduleAllAlarmsUseCase`.
- `data/local` — `AlarmatikaDatabase`, `AlarmEntity`, `ActiveAlarmSessionEntity`, `WakeUpHistoryEntity`, DAO, dan `Migrations`.
- `data/repository` — Implementasi `AlarmRepository`, `ActiveSessionRepository`, `HistoryRepository`.
- `data/backup` — `LocalBackupManager` (SAF + JSON schema validator — Fase 3).
- `platform/scheduler` — `AndroidAlarmScheduler` (`AlarmManager.setAlarmClock`).
- `platform/receiver` — `AlarmReceiver`, `BootReceiver`.
- `platform/service` — `AlarmRingingService`, `AudioFadeController`, `VolumeFloorEnforcer`, `VibrationController`.
- `platform/permission` — `PermissionInspector`.
- `ui/` — `theme`, `navigation`, `list`, `editor`, `challenge`, `permissions`, `history`.

---

## 2. Antarmuka Modul & Kontrak Inti (Module Interfaces)

### 2.1 Domain Math Engine (`MathQuestionGenerator`)

```kotlin
enum class DifficultyLevel { MUDAH, SEDANG, SULIT }

data class MathQuestion(
    val expression: String,      // contoh: "14 × 6" atau "(8 × 5) - 7"
    val expectedAnswer: Int      // selalu >= 1 (bilangan bulat positif)
)

interface MathQuestionGenerator {
    fun generate(
        level: DifficultyLevel,
        previousExpression: String? = null
    ): MathQuestion
}
```

**Aturan Algoritma Deterministik per Level (Menjamin `expectedAnswer >= 1`, Tanpa Desimal/Negatif):**
- **`MUDAH`:** Pilih acak `+` atau `-` dengan operand `a, b ∈ [1..15]`.
  - Penjumlahan: `a + b` (`>= 2`).
  - Pengurangan: Jika `a == b`, ubah `a = b + random(1..5)`; jika `a < b`, tukar `(a, b)` -> hasil selalu `>= 1`.
- **`SEDANG`:** Pilih acak dari 4 operasi:
  - `+`: `a, b ∈ [10..99]`.
  - `-`: `a ∈ [20..99]`, `b ∈ [10 until a]` -> hasil `>= 1`.
  - `×`: `a, b ∈ [2..12]`.
  - `÷`: Konstruksi terbalik: pilih `divisor ∈ [2..12]`, `quotient ∈ [2..12]`, `dividend = divisor * quotient` -> ekspresi `"$dividend ÷ $divisor"`, jawaban `quotient`.
- **`SULIT`:** Pilih acak dari 4 pola:
  1. Perkalian 2 digit × 1–2 digit: `a ∈ [12..49]`, `b ∈ [3..19]` (hindari kelipatan 10 trivial terlalu sering).
  2. Pembagian bulat 2–3 digit: `divisor ∈ [4..19]`, `quotient ∈ [11..35]`, `dividend = divisor * quotient`.
  3. Campuran 2 langkah `(a × b) + c`: `a ∈ [4..15]`, `b ∈ [3..12]`, `c ∈ [5..49]`.
  4. Campuran 2 langkah `(a × b) - c`: `a ∈ [5..15]`, `b ∈ [4..12]`, `c ∈ [5 until (a * b)]` -> hasil `>= 1`.
- **Anti-Duplikasi:** Ulangi generasi (maks 5 percobaan) jika `expression == previousExpression`.

### 2.2 Kalkulator Jadwal (`NextTriggerCalculator`)

```kotlin
interface NextTriggerCalculator {
    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDaysMask: Int, // Bitmask: Mon=1<<0 .. Sun=1<<6; 0 = One-Shot
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long
}
```
- Jika `repeatDaysMask == 0` (*one-shot*): kandidat = `now` pada `hour:minute:00.000`; jika `kandidat <= now`, tambah `1 hari`.
- Jika `repeatDaysMask != 0`: iterasi offset hari `0..7` dari `now`, pilih kandidat pertama yang bit harinya aktif dan `kandidat > now`.

### 2.3 Kontrak Scheduler & Repository

```kotlin
interface AlarmScheduler {
    fun scheduleNext(alarm: Alarm): Long?
    fun scheduleSnooze(alarmId: Long, triggerAtMillis: Long)
    fun scheduleRetrigger(alarmId: Long, delayMillis: Long = 5_000L)
    fun cancel(alarmId: Long)
    suspend fun rescheduleAllEnabled()
}

interface AlarmRepository {
    fun observeAlarms(): Flow<List<Alarm>>
    suspend fun getById(id: Long): Alarm?
    suspend fun getEnabledAlarms(): List<Alarm>
    suspend fun upsert(alarm: Alarm): Long
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun delete(id: Long)
}
```

### 2.4 Kontroler Audio, Fade-In & Anti-Cheat (`AlarmRingingService`)
- **`AudioFadeController`:** Memutar audio menggunakan `MediaPlayer` dengan `AudioAttributes.USAGE_ALARM` & `CONTENT_TYPE_SONIFICATION` (looping = `true`). Memulai coroutine yang menaikkan `mediaPlayer.setVolume(gain, gain)` dari `0.15f` ke `1.0f` secara bertahap selama **30.000 ms** (interval 250 ms, 120 langkah). Jika `ringtoneUri` gagal dimuat, fallback berurutan ke `Settings.System.DEFAULT_ALARM_ALERT_URI` -> `R.raw.alarm_fallback_tone`.
- **`VolumeFloorEnforcer`:** Menyimpan volume awal `STREAM_ALARM` sebelum alarm mulai. Mengamati perubahan volume via `ContentObserver` pada `Settings.System.CONTENT_URI` + polling pengaman ringan (500 ms) saat service aktif. Jika volume `STREAM_ALARM < floorIndex` (default 60% dari `getStreamMaxVolume(STREAM_ALARM)` atau sesuai konfigurasi alarm), segera memanggil `audioManager.setStreamVolume(STREAM_ALARM, floorIndex, 0)`. Volume awal dikembalikan saat service berhenti.
- **`AutoTimeoutWatcher`:** Menghitung sisa waktu dari `startedAtEpochMs`: `remainingMs = (15 * 60 * 1000L) - (now - startedAtEpochMs)`. Ketika `remainingMs <= 0`, memicu `ACTION_TIMEOUT_MISSED` -> hentikan audio/getar, lepas `WakeLock`, catat riwayat `MISSED`, kirim notifikasi `"Alarm Terlewat"`, dan tutup sesi.
- **Anti-Force-Close (`onTaskRemoved`):** Saat pengguna menyapu aplikasi dari *Recent Apps*, `AlarmRingingService.onTaskRemoved()` memeriksa tabel `active_alarm_sessions`. Jika status masih `RINGING` dan belum mencapai batas 15 menit, service segera memanggil `AlarmScheduler.scheduleRetrigger(alarmId, 5_000L)`.

---

## 3. Skema Data (Data Schemas)

### 3.1 Skema Room Database (`AlarmatikaDatabase`, `version = 1` -> `version = 2` pada Fase 3)

```kotlin
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val hour: Int,                              // 0..23
    val minute: Int,                            // 0..59
    val label: String = "",
    val repeatDaysMask: Int = 0,                // 0 = one-shot, bit 0..6 = Mon..Sun
    val isEnabled: Boolean = true,
    val difficulty: String = "SEDANG",          // MUDAH | SEDANG | SULIT
    val questionCount: Int = 3,                 // 1..10 (default 3)
    val maxSnoozeCount: Int = 2,                // 0..2 (0 = nonaktif)
    val snoozeDurationMinutes: Int = 5,         // default 5 menit
    val ringtoneUri: String? = null,            // null = default sistem
    val vibrateEnabled: Boolean = true,
    val volumeFloorPercent: Int = 60,           // 30..100
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "active_alarm_sessions")
data class ActiveAlarmSessionEntity(
    @PrimaryKey val alarmId: Long,
    val status: String,                         // RINGING | SNOOZED | QUEUED
    val startedAtEpochMs: Long,                 // referensi batas keras 15 menit
    val targetQuestionCount: Int,
    val solvedCount: Int = 0,
    val wrongAttempts: Int = 0,
    val snoozeCountUsed: Int = 0,
    val originalAlarmVolume: Int
)

// Ditambahkan via Migration(1, 2) pada Fase 3
@Entity(tableName = "wake_up_history")
data class WakeUpHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val alarmId: Long?,
    val alarmLabelSnapshot: String,
    val scheduledTimeEpochMs: Long,
    val triggeredAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val durationSeconds: Int,
    val difficulty: String,
    val questionCount: Int,
    val wrongAttempts: Int,
    val snoozeCountUsed: Int,
    val outcome: String                         // DISMISSED | MISSED
)
```

### 3.2 Skema File Backup Lokal JSON (Fase 3)

```json
{
  "schemaVersion": 1,
  "exportedAtEpochMs": 1765600000000,
  "appVersion": "1.2.0",
  "alarms": [
    {
      "hour": 5,
      "minute": 30,
      "label": "Bangun Kerja",
      "repeatDaysMask": 31,
      "isEnabled": true,
      "difficulty": "SEDANG",
      "questionCount": 3,
      "maxSnoozeCount": 2,
      "snoozeDurationMinutes": 5,
      "ringtoneUri": null,
      "vibrateEnabled": true,
      "volumeFloorPercent": 60
    }
  ]
}
```

### 3.3 Deklarasi Kritis `AndroidManifest.xml`
- **Izin:** `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM` (Android 14+ untuk aplikasi alarm), `USE_FULL_SCREEN_INTENT`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `VIBRATE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. (**Tanpa** `INTERNET`.)
- **`AlarmChallengeActivity`:** `android:exported="false"`, `android:launchMode="singleInstance"`, `android:excludeFromRecents="true"`, `android:showOnLockScreen="true"`, `android:screenOrientation="portrait"`, `android:taskAffinity=""`.
- **`AlarmRingingService`:** `android:exported="false"`, `android:foregroundServiceType="mediaPlayback"`.
- **`AlarmReceiver`:** `android:exported="false"`.
- **`BootReceiver`:** `android:exported="true"` hanya dengan intent-filter `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`.

---

## 4. Penanganan Error & Strategi Pemulihan (Error Handling)

| Skenario Error | Penyebab | Penanganan Sistem | Dampak ke Pengguna |
|---|---|---|---|
| **Izin Exact Alarm Ditolak / Dicabut** | Pengguna menonaktifkan izin di Android 12–15 (`SecurityException`) | Tangkap `SecurityException` di `AlarmScheduler`; tampilkan status `Perlu Tindakan` di banner utama & `PermissionHealthScreen` dengan intent langsung ke `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`. | Pengguna langsung diarahkan memperbaiki izin; aplikasi tidak crash. |
| **Full-Screen Intent Ditolak (Android 14+)** | `NotificationManager.canUseFullScreenIntent() == false` | Tetap tampilkan notifikasi *high-priority* berbunyi terus-menerus dengan tombol aksi `"Buka Tantangan"` sambil menandai status izin di `PermissionHealthScreen`. | Alarm tetap berbunyi dan dapat dibuka lewat notifikasi. |
| **URI Nada Lokal Gagal Dimuat** | File MP3/nada lokal dihapus pengguna atau izin URI hilang (`IOException` / `SecurityException`) | Catch pada `MediaPlayer.setDataSource()`, otomatis fallback ke `DEFAULT_ALARM_ALERT_URI`, dan bila gagal lagi fallback ke `res/raw/alarm_fallback_tone`. | Alarm tetap berbunyi tanpa pernah hening. |
| **Gagal Start Foreground Service** | Batasan OEM / `ForegroundServiceStartNotAllowedException` | Pastikan pemicuan menggunakan `setAlarmClock()` (memiliki pengecualian resmi Android untuk memulai FGS dari background); bungkus dengan try-catch & fallback notifikasi prioritas tinggi. | Meminimalkan risiko crash pada OEM agresif. |
| **File JSON Backup Rusak / Tidak Valid (Fase 3)** | File bukan JSON, ukuran `> 2 MB`, `schemaVersion` tidak dikenali, atau nilai field di luar rentang | Validasi penuh sebelum membuka transaksi Room; batalkan seluruh proses import (atomik *all-or-nothing*). | Data alarm yang ada tetap aman; pesan error spesifik ditampilkan. |

---

## 5. Penanganan Edge Cases Teknis (Edge Cases)

1. **Benturan Dua Alarm pada Menit yang Sama:** Ketika `AlarmReceiver` menerima alarm B saat sesi alarm A sedang `RINGING`, alarm B disimpan ke `active_alarm_sessions` dengan status `QUEUED`. Begitu alarm A selesai di-*dismiss*, `AlarmRingingService` memeriksa apakah ada sesi `QUEUED` dan langsung memulainya (atau jika alarm identik waktunya, tidak pernah membuka dua `MediaPlayer` secara bersamaan).
2. **Proses Dimatikan Saat Tantangan Berjalan (`Process Death` / Re-Trigger):** Saat `AlarmRingingService` terpicu ulang (`EXTRA_IS_RETRIGGER = true`), service memuat `ActiveAlarmSessionEntity` dari Room. Progres `solvedCount`, `snoozeCountUsed`, dan sisa jendela 15 menit (`15m - elapsed`) dipertahankan, sementara soal baru digenerasi untuk sisa soal yang belum terjawab.
3. **Perubahan Jam / Zona Waktu Sistem:** `BootReceiver` menerima `ACTION_TIME_CHANGED` dan `ACTION_TIMEZONE_CHANGED`, lalu menjalankan `RescheduleAllAlarmsUseCase` via `goAsync()` + Coroutine agar seluruh `PendingIntent` diselaraskan dengan jam lokal baru.
4. **Panggilan Telepon Aktif Saat Alarm Berbunyi:** `AudioFadeController` memeriksa `AudioManager.mode == MODE_IN_CALL`. Jika pengguna sedang bertelepon, audio alarm diturunkan/diubah menjadi getaran singkat + notifikasi aktif agar tidak memutus komunikasi darurat, lalu kembali penuh setelah panggilan selesai jika masih dalam batas 15 menit.
5. **Batas Input Keypad & Spam Klik:** Input kotak jawaban dibatasi maksimal `6` digit (cukup untuk seluruh rentang level `SULIT`). Menekan `✓` saat input kosong diabaikan; tombol `✓` di-*debounce* singkat (`200ms`) agar ketukan ganda tak sengaja tidak dianggap menjawab soal berikutnya dengan jawaban kosong/salah.

---

## 6. Strategi Pengujian (Testing Strategy)

### 6.1 Unit Tests (JVM — Wajib Lulus Sebelum Build APK)
- **`MathQuestionGeneratorTest`:**
  - *Fuzz test* **10.000 iterasi** untuk masing-masing level (`MUDAH`, `SEDANG`, `SULIT`).
  - Memverifikasi parser evaluasi independen menghasilkan nilai sama persis dengan `expectedAnswer`.
  - Menegaskan `expectedAnswer >= 1`, tidak ada pembagian bersisa/desimal, tidak ada pembagian nol, dan soal berurutan tidak pernah identik.
- **`NextTriggerCalculatorTest`:**
  - Uji *one-shot* sebelum & sesudah jam saat ini.
  - Uji pengulangan harian lintas akhir pekan (Minggu malam -> Senin pagi), semua hari aktif, dan pergantian bulan/tahun kabisat.
- **`BackupValidatorTest` (Fase 3):**
  - Uji round-trip serialisasi JSON dan penolakan data korup / `hour = 25` / `questionCount = 0`.

### 6.2 Integration & UI Instrumentation Tests (AndroidX)
- **`AlarmatikaDatabaseTest`:** Uji CRUD DAO, query alarm aktif, state `ActiveAlarmSessionEntity`, dan `MigrationTestHelper` untuk migrasi v1 -> v2 (Fase 3).
- **`AlarmChallengeScreenTest` (Compose UI Test):**
  - Verifikasi tombol keypad `0–9`, `⌫`, `✓` tampil tanpa tombol `-`/`.`.
  - Verifikasi jawaban benar memajukan `1/3 -> 2/3 -> 3/3` dan memicu callback dismiss.
  - Verifikasi jawaban salah memicu state error, mengosongkan input, dan mengganti ekspresi soal.
  - Verifikasi tombol Snooze tersembunyi saat `maxSnoozeCount == 0` atau saat jatah habis.

### 6.3 Protokol Verifikasi Perangkat Fisik (ADB & OEM Testing)
1. **Uji Doze Mode:** Setel alarm 3 menit ke depan, matikan layar, jalankan `adb shell dumpsys deviceidle force-idle`, verifikasi alarm berbunyi dengan deviasi `< 5 detik` dan tampil langsung di atas lockscreen.
2. **Uji Audio Fade-In & Volume Floor:** Saat alarm berbunyi, tekan *Volume Down* berulang kali dan verifikasi volume ditahan di floor; diamkan 15 menit pada uji terpisah untuk memverifikasi auto-stop + notifikasi *Missed Alarm*.
3. **Uji Anti-Cheat Force-Close:** Saat alarm berbunyi, tekan tombol *Back* (harus diblokir), lalu sapu aplikasi dari *Recent Apps* dan verifikasi *re-trigger* otomatis aktif dengan sisa soal & sisa snooze tidak ter-reset.
4. **Uji Reboot Recovery:** Aktifkan 2 alarm, jalankan `adb reboot`, lalu verifikasi melalui `adb shell dumpsys alarm | grep alarmatika` bahwa jadwal aktif terdaftar kembali otomatis.
5. **Uji Izin Android 14/15:** Cabut izin Exact Alarm, Full-Screen Intent, dan Notifikasi melalui Settings sistem, buka app, pastikan banner peringatan & `PermissionHealthScreen` mendeteksi secara akurat.
