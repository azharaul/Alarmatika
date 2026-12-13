---
id: spc_01M9QM001HZ6JJ08YEP4MC8VFN
title: "Alarmatika — System Architecture Specification"
type: architecture
version: 1
status: approved
updated: 2026-12-13T11:53:15.126Z
---
# Spesifikasi Arsitektur Sistem: Alarmatika

**Proyek:** Alarmatika (`alarmatika`)  
**Platform:** Native Android (`minSdk = 26`, `targetSdk = 35`)  
**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room Database, Coroutines/Flow, Hilt DI  
**Paradigma:** 100% Offline-First, Clean Architecture + MVVM (Unidirectional Data Flow)

---

## 1. Komponen Tingkat Tinggi (High-Level Components)

Alarmatika dibangun sebagai aplikasi Android native *single-module* yang terstruktur ketat dalam 4 lapisan (*layered architecture*) guna memisahkan logika bisnis inti dari siklus hidup komponen Android (`Activity`, `Service`, `BroadcastReceiver`).

```mermaid
flowchart TD
    subgraph UI["Presentation Layer (Jetpack Compose + ViewModel)"]
        MainAct["MainActivity (Alarm List, Editor, Permissions, History)"]
        ChalAct["AlarmChallengeActivity (Lockscreen Full-Screen + Custom Keypad)"]
    end

    subgraph Domain["Domain Layer (Pure Kotlin)"]
        MathGen["MathQuestionGenerator (3 Level, Bilangan Bulat Positif)"]
        NextCalc["NextTriggerCalculator (Harian / One-Shot / Snooze)"]
        UseCases["Alarm & Session UseCases"]
    end

    subgraph System["Android Platform & Anti-Cheat Layer"]
        Sched["AlarmScheduler (AlarmManager.setAlarmClock)"]
        AlarmRcv["AlarmReceiver (Trigger & Re-trigger)"]
        BootRcv["BootReceiver (Boot, Time & Timezone)"]
        Svc["AlarmRingingService (Foreground Service, Audio Fade-In, Volume Floor, 15m Timeout, WakeLock)"]
        Perm["PermissionInspector (API 26-35 & Battery Opt)"]
    end

    subgraph Data["Local Data Layer (100% Offline)"]
        Room["AlarmatikaDatabase (Room SQLite)"]
        Backup["LocalBackupManager (SAF + JSON)"]
    end

    MainAct --> UseCases
    MainAct --> Perm
    MainAct --> Backup
    ChalAct --> MathGen
    ChalAct --> Svc
    UseCases --> NextCalc
    UseCases --> Sched
    UseCases --> Room
    Sched --> AlarmRcv
    BootRcv --> Sched
    BootRcv --> Room
    AlarmRcv --> Svc
    Svc --> ChalAct
    Svc --> Room
    Svc --> Sched
    Backup --> Room
```

### Tanggung Jawab Tiap Komponen Utama
1. **Presentation Layer:**
   - `MainActivity`: Menampung navigasi Compose utama (Daftar Alarm, Buat/Edit Alarm + Dialog Tes Soal, Layar Cek Izin & Panduan Battery Optimization, serta Layar Riwayat & Backup di Fase 3).
   - `AlarmChallengeActivity`: Aktivitas khusus terisolasi (`showWhenLocked`, `turnScreenOn`, blokir tombol *Back*, tanpa *IME* sistem) yang hanya diluncurkan saat sesi alarm aktif berlangsung.
2. **Domain Layer (Pure Kotlin, bebas dependensi Android):**
   - `MathQuestionGenerator`: Menghasilkan soal matematika terverifikasi sesuai level (`MUDAH`, `SEDANG`, `SULIT`) dengan jaminan hasil bilangan bulat positif (`>= 1`).
   - `NextTriggerCalculator`: Menghitung epoch timestamp (`triggerAtMillis`) berikutnya secara deterministik berdasarkan jam/menit, hari pengulangan, dan zona waktu lokal perangkat.
   - `AlarmUseCases`: Mengorkestrasi transaksi CRUD alarm beserta sinkronisasi jadwal ke `AlarmScheduler`.
3. **Android Platform & Anti-Cheat Layer:**
   - `AlarmScheduler`: Pembungkus `AlarmManager.setAlarmClock()` untuk pemicuan presisi tinggi yang kebal terhadap *Doze mode*, sekaligus menangani jadwal *Snooze* dan *Re-trigger* anti force-close.
   - `AlarmReceiver` & `BootReceiver`: Titik masuk *system broadcast* yang meneruskan pemicuan ke `AlarmRingingService` atau menjadwalkan ulang seluruh alarm aktif pasca reboot / perubahan jam sistem.
   - `AlarmRingingService`: *Foreground Service* pemilik penuh siklus hidup alarm aktif — mengelola `WakeLock`, `MediaPlayer` (`USAGE_ALARM`), *fade-in* volume 30 detik, *Volume Floor Enforcer*, `VibrationEffect`, timer otomatis 15 menit (*Missed Alarm*), dan deteksi penutupan paksa (`onTaskRemoved`).
   - `PermissionInspector`: Mengaudit status izin sesuai `Build.VERSION.SDK_INT` (API 26–35) dan membentuk `Intent` langsung ke pengaturan sistem.
4. **Local Data Layer:**
   - `AlarmatikaDatabase` (Room SQLite): Penyimpanan persisten lokal untuk konfigurasi alarm, sesi alarm aktif (ketahanan anti-cheat), dan riwayat bangun.
   - `LocalBackupManager` (Fase 3): Serialisasi/deserialisasi JSON berversi melalui *Storage Access Framework* (SAF).

---

## 2. Batas Kepemilikan Data (Data Ownership Boundaries)

Setiap entitas data memiliki tepat satu pemilik otoritatif (*Single Source of Truth*) agar tidak terjadi desinkronisasi antara UI, database, dan jadwal sistem OS:

| Domain Data | Pemilik Otoritatif (SSoT) | Konsumen | Aturan Sinkronisasi & Konsistensi |
|---|---|---|---|
| **Konfigurasi Alarm** (waktu, hari, nada, level, jumlah soal, batas snooze) | `AlarmRepository` (Tabel Room `alarms`) | `MainActivity` ViewModels, `AlarmScheduler`, `BootReceiver`, `AlarmRingingService` | Seluruh mutasi wajib melewati `AlarmRepository` dalam transaksi, diikuti rekonsiliasi segera ke `AlarmScheduler`. |
| **Jadwal OS (`AlarmManager`)** | `AlarmScheduler` (Derived State dari Room) | Android OS | Bukan sumber kebenaran; selalu dapat dibangun ulang 100% dari tabel `alarms` kapan saja (saat reboot, ubah waktu, atau import backup). |
| **Sesi Alarm Aktif** (`activeAlarmId`, `solvedCount`, `snoozeCountUsed`, `startedAtMs`, `state`) | `ActiveSessionRepository` (Tabel Room `active_alarm_sessions`) | `AlarmRingingService`, `AlarmChallengeViewModel`, `BootReceiver` | Ditulis sebelum layar tantangan tampil dan diperbarui setiap soal terjawab/snooze. Menjamin progres & sisa soal bertahan jika proses dimatikan paksa. |
| **Soal Matematika Aktif** (ekspresi saat ini & input keypad sementara) | `AlarmChallengeViewModel` (In-memory) | `AlarmChallengeActivity` | Dibuang saat jawaban salah (langsung ganti soal baru) atau saat sesi di-*re-trigger*; jumlah soal tersisa tetap mengacu pada `ActiveSessionRepository`. |
| **Riwayat Bangun** (Fase 3) | `HistoryRepository` (Tabel Room `wake_up_history`) | `HistoryViewModel` | Bersifat *append-only* oleh `AlarmRingingService` tepat ketika sesi berakhir sebagai `DISMISSED` atau `MISSED`. |
| **Aset Nada Dering & File Backup JSON** | Penyimpanan Lokal Perangkat via Android URI / SAF | `AudioPlayerController`, `LocalBackupManager` | Aplikasi hanya menyimpan string URI tervalidasi (dengan `takePersistableUriPermission` bila diperlukan) dan selalu menyediakan fallback audio internal. |

---

## 3. Desain Antarmuka Internal & Penyimpanan (API & Storage Design)

Karena aplikasi 100% offline tanpa backend HTTP, seluruh antarmuka merupakan kontrak internal Kotlin, Intent Android, dan skema penyimpanan lokal.

### 3.1 Kontrak Antarmuka Layanan Internal
- **`AlarmScheduler` Interface:**
  - `scheduleNext(alarm: Alarm): Long?` — menghitung dan mendaftarkan jadwal berikutnya via `setAlarmClock()`.
  - `scheduleSnooze(alarmId: Long, triggerAtMillis: Long)` — menjadwalkan ulang sesi snooze aktif.
  - `scheduleRetrigger(alarmId: Long, delayMillis: Long = 5_000L)` — menjadwalkan pemicuan ulang cepat saat terdeteksi *task removal* / penutupan paksa.
  - `cancel(alarmId: Long)` — membatalkan `PendingIntent` utama, snooze, maupun re-trigger milik `alarmId`.
  - `rescheduleAllEnabled()` — rekonsiliasi massal seluruh alarm aktif dari Room DB.
- **`AlarmRingingService` Intent Actions:**
  - `ACTION_START_ALARM` (`EXTRA_ALARM_ID`, `EXTRA_IS_RETRIGGER`, `EXTRA_IS_SNOOZE`)
  - `ACTION_ADVANCE_PROGRESS` (`EXTRA_SOLVED_COUNT`) — sinkronisasi progres soal ke sesi aktif.
  - `ACTION_DISMISS_SOLVED` (`EXTRA_WRONG_ATTEMPTS`) — menghentikan audio/getar/wakelock, mencatat riwayat `DISMISSED`, menjadwalkan pengulangan berikutnya, dan menutup sesi.
  - `ACTION_SNOOZE` — memvalidasi `snoozeCountUsed < maxSnoozeCount`, menghentikan audio sementara, menambah counter snooze, dan menjadwalkan snooze.
  - `ACTION_TIMEOUT_MISSED` — dipicu otomatis pada menit ke-15 untuk mencatat `MISSED`, menampilkan notifikasi terlewat, dan membersihkan resource.

### 3.2 Desain Penyimpanan Lokal (Room SQLite)
- **`alarms` (Tabel Utama):** Menyimpan definisi tiap alarm (`id`, `hour`, `minute`, `label`, `repeatDaysMask`, `isEnabled`, `difficulty`, `questionCount`, `maxSnoozeCount`, `snoozeDurationMinutes`, `ringtoneUri`, `vibrateEnabled`, `volumeFloorPercent`, `createdAt`, `updatedAt`).
- **`active_alarm_sessions` (Tabel Ketahanan Anti-Cheat):** Menyimpan sesi alarm yang sedang berlangsung (`sessionId`, `alarmId`, `status` [`RINGING`, `SNOOZED`], `startedAtEpochMs`, `targetQuestionCount`, `solvedCount`, `wrongAttempts`, `snoozeCountUsed`). Maksimal 1 sesi `RINGING` pada satu waktu; jika ada alarm kedua bersamaan, antrean ditangani secara deterministik.
- **`wake_up_history` (Tabel Fase 3):** Menyimpan log historis (`id`, `alarmId`, `alarmLabelSnapshot`, `scheduledTimeMs`, `triggeredAtMs`, `finishedAtMs`, `durationSeconds`, `difficulty`, `questionCount`, `wrongAttempts`, `snoozeCountUsed`, `outcome` [`DISMISSED`, `MISSED`]).
- **Strategi Evolusi Skema:** Menggunakan ekspor skema Room (`exportSchema = true`) dan migrasi eksplisit (`Migration(1, 2)`) saat tabel `wake_up_history` ditambahkan di Fase 3 agar data alarm yang sudah terpasang di perangkat pribadi tidak pernah hilang.
- **Format Backup JSON (Fase 3):** Berstruktur root `{ "schemaVersion": 1, "exportedAtEpochMs": ..., "appVersion": "...", "alarms": [...] }` yang diserialisasi secara deterministik menggunakan `kotlinx.serialization`.

---

## 4. Batasan Keamanan, Privasi & Izin Sistem (Security Guardrails)

1. **Isolasi Zero-Network:** `AndroidManifest.xml` dilarang mendeklarasikan `android.permission.INTERNET` maupun `ACCESS_NETWORK_STATE`. Dengan demikian sistem operasi Android sendiri menegakkan jaminan 100% offline dan nol kebocoran data.
2. **Prinsip Least Privilege untuk Izin Android 8–15:**
   - Hanya meminta izin yang terikat langsung pada fungsi alarm: `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `VIBRATE`, dan `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
   - Tidak meminta izin penyimpanan luas (`READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`); pemilihan nada lokal dan backup JSON menggunakan URI/SAF yang terlingkup (*scoped*).
3. **Proteksi Komponen IPC Android:**
   - `AlarmReceiver`, `AlarmRingingService`, dan `AlarmChallengeActivity` diatur `android:exported="false"` sehingga aplikasi pihak ketiga tidak dapat memicu atau menghentikan alarm secara tidak sah.
   - `BootReceiver` hanya menerima action sistem yang eksplisit (`ACTION_BOOT_COMPLETED`, `ACTION_LOCKED_BOOT_COMPLETED`, `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`) dan melakukan pengecekan `intent.action` di awal `onReceive()`.
4. **Validasi Ketat Import JSON (Fase 3):**
   - Menolak file di atas batas ukuran wajar (misal `> 2 MB`) sebelum parsing untuk mencegah *OutOfMemoryError*.
   - Memvalidasi `schemaVersion`, rentang waktu (`hour in 0..23`, `minute in 0..59`), `questionCount in 1..10`, `maxSnoozeCount in 0..2`, dan enum `difficulty` sebelum menjalankan transaksi insert/replace ke Room.
5. **Pengaman Resource (WakeLock & Audio Safety):**
   - `PowerManager.WakeLock` selalu diakuisisi dengan batas timeout keras (`15 menit + buffer 5 detik`), bukan tanpa batas, sehingga kegagalan tak terduga sekalipun tidak akan menahan CPU menyala selamanya.
   - Level volume `STREAM_ALARM` awal dicatat sebelum alarm berbunyi dan dikembalikan saat sesi berakhir agar tidak mengubah konfigurasi audio sistem pengguna secara permanen.

---

## 5. Keputusan Arsitektur Utama (Key ADRs)

### ADR-01: Native Android (Kotlin + Jetpack Compose + Room) dibanding Cross-Platform
- **Keputusan:** Membangun aplikasi secara native Android dengan Kotlin, Jetpack Compose, dan Room DB (`minSdk = 26`, `targetSdk = 35`).
- **Alasan:** Aplikasi alarm anti-cheat sangat bergantung pada API OS tingkat rendah (`AlarmManager.setAlarmClock`, `ForegroundService`, `Full-Screen Intent`, `AudioManager` volume enforcement, `BootReceiver`, dan izin Android 12–15). Pendekatan native menghilangkan overhead *platform channel*, mempercepat *cold start* di lockscreen (`< 1 detik`), dan mempermudah debugging quirk OEM.
- **Konsekuensi:** Tidak dapat dikompilasi ke iOS (sesuai ruang lingkup pribadi Android-only).

### ADR-02: `AlarmManager.setAlarmClock()` + `ForegroundService` dibanding `WorkManager`
- **Keputusan:** Menggunakan `AlarmManager.setAlarmClock()` untuk pemicuan presisi dan `AlarmRingingService` (Foreground Service tipe `mediaPlayback`) untuk menjalankan audio, getar, fade-in, dan timer 15 menit.
- **Alasan:** `WorkManager` dirancang untuk tugas latar belakang *deferrable* yang dapat ditunda oleh *Doze mode*. Sebaliknya, `setAlarmClock()` adalah API resmi Android dengan prioritas tertinggi untuk jam alarm yang menembus *Doze mode* dan menampilkan ikon alarm di status bar.
- **Konsekuensi:** Membutuhkan penanganan izin `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` dan notifikasi foreground permanen selama alarm berbunyi.

### ADR-03: `AlarmChallengeActivity` Terpisah untuk Lockscreen dibanding Single-Activity Penuh
- **Keputusan:** Memisahkan `AlarmChallengeActivity` dari `MainActivity` dengan atribut khusus lockscreen (`showWhenLocked`, `turnScreenOn`, `excludeFromRecents`, `launchMode="singleInstance"`).
- **Alasan:** Menjaga agar layar tantangan dapat muncul seketika di atas lockscreen tanpa mengekspos *back stack* `MainActivity` (sehingga pengguna tidak dapat membuka layar daftar alarm lalu menonaktifkan atau mengedit alarm dari balik layar kunci).
- **Konsekuensi:** Perlu koordinasi state ringan via `AlarmRingingService` dan `ActiveSessionRepository`.

### ADR-04: Persistensi `ActiveAlarmSession` di Room DB untuk Ketahanan Anti-Cheat
- **Keputusan:** Menyimpan state sesi alarm yang sedang berlangsung (sisa soal, jumlah snooze terpakai, timestamp mulai) di tabel Room `active_alarm_sessions`, bukan hanya di memori `Service` atau `ViewModel`.
- **Alasan:** Jika pengguna menyingkirkan aplikasi dari *Recent Apps* atau OS mematikan proses, sistem dapat membaca ulang sesi aktif saat *re-trigger* atau pasca reboot tanpa me-reset batas 2x Snooze maupun waktu batas 15 menit.
- **Konsekuensi:** Sedikit penambahan I/O lokal ringan (beberapa baris kecil di SQLite) saat sesi dimulai, diperbarui, dan diselesaikan.

### ADR-05: `MathQuestionGenerator` Pure Kotlin dengan Jaminan Bilangan Bulat Positif
- **Keputusan:** Mengimplementasikan generator soal sebagai kelas pure Kotlin tanpa dependensi Android, menggunakan konstruksi terbalik untuk pembagian (`dividend = divisor * quotient`) dan penjaminan operand (`a > b`) untuk pengurangan.
- **Alasan:** Menjamin 100% secara matematis bahwa tidak pernah ada hasil negatif, pecahan/desimal, atau pembagian dengan nol, serta memungkinkan uji unit & *fuzz testing* 10.000+ iterasi dalam hitungan milidetik di JVM.
- **Konsekuensi:** Keypad layar tantangan cukup memiliki tombol `0–9`, Hapus, dan Konfirmasi sehingga tombol dapat dibuat jauh lebih besar dan ergonomis.

### ADR-06: Backup Lokal Berbasis JSON via Storage Access Framework (SAF)
- **Keputusan:** Pada Fase 3, fitur pencadangan menggunakan file JSON berversi melalui Android SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) tanpa izin penyimpanan penuh.
- **Alasan:** Tetap mematuhi prinsip 100% offline dan *Scoped Storage* Android 10–15, serta memungkinkan pengguna menyimpan/memindahkan file backup secara manual ke folder perangkat atau penyimpanan lokal pilihannya.
- **Konsekuensi:** Proses export/import dipicu secara manual oleh pengguna (bukan sinkronisasi latar belakang otomatis).
