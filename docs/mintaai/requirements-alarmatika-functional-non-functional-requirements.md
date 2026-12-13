---
id: spc_01M9QKZZTETA4BA12WZ8SS12XX
title: "Alarmatika — Functional & Non-Functional Requirements"
type: requirements
version: 1
status: approved
updated: 2026-12-13T11:53:14.905Z
---
# Spesifikasi Kebutuhan Fungsional & Non-Fungsional: Alarmatika

**Proyek:** Alarmatika (`alarmatika`)  
**Target Platform:** Native Android (`minSdk = 26`, `targetSdk = 35`) — Kotlin, Jetpack Compose, Room DB  
**Mode Operasi:** 100% Offline-First (Pemakaian Pribadi)

---

## 1. Kebutuhan Fungsional (Functional Requirements)

### FR-01 — Manajemen Daftar Alarm (CRUD & Toggle)
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Pengguna dapat melihat daftar seluruh alarm yang tersimpan (terurut berdasarkan waktu), membuat alarm baru, mengedit alarm yang ada, mengaktifkan/menonaktifkan alarm via *switch*, serta menghapus alarm.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Saat alarm baru disimpan dalam status aktif, data tersimpan secara persisten di Room DB, tampil pada daftar utama, dan langsung dijadwalkan di `AlarmManager`.
  2. Mengubah *switch* ke nonaktif segera membatalkan `PendingIntent` pada `AlarmManager` tanpa menghapus data alarm dari Room DB.
  3. Menghapus alarm membatalkan jadwal aktif di `AlarmManager` dan menghapus baris terkait dari Room DB (serta menampilkan pesan konfirmasi/undo singkat).
  4. Daftar utama menampilkan waktu alarm, label, ringkasan hari pengulangan, badge level kesulitan + jumlah soal, serta waktu hitung mundur menuju alarm aktif terdekat.

### FR-02 — Penjadwalan Sekali Jalan & Pengulangan Harian
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Setiap alarm mendukung penjadwalan satu kali (*one-shot*) maupun berulang pada kombinasi hari tertentu (Senin–Minggu) serta label teks opsional.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Jika tidak ada hari pengulangan yang dipilih dan waktu alarm sudah terlewat pada hari ini, sistem menjadwalkan pemicuan pada jam yang sama di hari berikutnya.
  2. Jika satu atau lebih hari pengulangan dipilih, sistem menghitung timestamp pemicuan terdekat yang jatuh pada salah satu hari terpilih.
  3. Setelah alarm berulang berhasil di-*dismiss* atau berstatus *Missed Alarm*, sistem otomatis menjadwalkan pemicuan untuk hari pengulangan berikutnya.
  4. Setelah alarm sekali jalan (*one-shot*) selesai di-*dismiss* atau berstatus *Missed Alarm*, status `isEnabled` otomatis berubah menjadi `false`.

### FR-03 — Konfigurasi Nada Dering Lokal, Fallback Audio & Getar
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Pengguna dapat memilih nada dering lokal perangkat (via *RingtoneManager* / picker audio lokal) serta mengaktifkan atau menonaktifkan getaran (*vibration*) per alarm.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Pengguna dapat memilih nada lokal dan mendengarkan pratinjau singkat saat memilih nada di layar konfigurasi.
  2. URI nada dering yang dipilih tersimpan persisten per alarm (dengan izin akses persisten bila menggunakan file lokal).
  3. Jika URI nada lokal terhapus, korup, atau tidak dapat dibaca saat alarm berbunyi, aplikasi otomatis melakukan *fallback* ke nada alarm default sistem (`DEFAULT_ALARM_ALERT_URI`) atau aset audio bawaan di `res/raw` tanpa crash.
  4. Jika opsi getar aktif, perangkat bergetar dengan pola berulang menggunakan `VibrationEffect` selama alarm berbunyi dan berhenti seketika saat alarm selesai/snooze.

### FR-04 — Konfigurasi Tantangan Matematika per Alarm
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Setiap alarm memiliki konfigurasi tantangan matematika independen meliputi tingkat kesulitan (`MUDAH`, `SEDANG`, `SULIT`) dan jumlah soal yang wajib dijawab.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Pembuatan alarm baru menggunakan nilai default: jumlah soal = **3** dan tingkat kesulitan default yang jelas (misal `SEDANG`).
  2. Pengguna dapat mengubah jumlah soal per alarm (rentang valid `1` hingga `10` soal) serta memilih salah satu dari 3 level kesulitan.
  3. Perubahan konfigurasi tersimpan pada masing-masing entitas alarm dan diterapkan tepat saat alarm tersebut berbunyi.

### FR-05 — Generator Soal Matematika Bilangan Bulat Positif
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Sistem menghasilkan soal matematika acak berdasarkan tingkat kesulitan dengan dukungan operasi `+`, `-`, `×`, `÷` dan jaminan hasil akhir selalu berupa bilangan bulat positif (`>= 1`).
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. **Level Mudah:** Hanya menggunakan operasi `+` dan `-` dengan operand dalam rentang `1–15`; pada pengurangan `a - b`, dipastikan `a > b` sehingga hasil selalu `>= 1`.
  2. **Level Sedang:** Mencakup operasi `+` dan `-` dua digit (`10–99`, hasil `>= 1`) serta perkalian (`a × b`) dan pembagian (`(a × b) ÷ a = b`) dengan faktor hingga `12 × 12`, selalu habis dibagi tanpa sisa/desimal.
  3. **Level Sulit:** Mencakup operasi campuran 2 langkah (contoh `(a × b) + c`, `(a × b) - c`, `(a + b) × c`) atau perkalian/pembagian 2 digit × 1–2 digit, dengan jaminan hasil antara dan hasil akhir berupa bilangan bulat positif (`>= 1`) serta tidak pernah terjadi pembagian dengan nol.
  4. Soal yang baru digenerasi tidak boleh identik secara berturut-turut dengan soal tepat sebelumnya dalam satu sesi.

### FR-06 — Tombol Tes Soal (Pratinjau Tantangan)
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Layar buat/edit alarm menyediakan tombol **Tes Soal** agar pengguna dapat mencoba tampilan keypad dan tingkat kesulitan soal secara langsung.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Menekan tombol **Tes Soal** membuka layar/dialog tantangan menggunakan level kesulitan dan jumlah soal yang sedang dipilih pada form.
  2. Mode tes tidak membunyikan audio alarm, tidak mengunci tombol Back, dan tidak mencatat data ke riwayat bangun.
  3. Perilaku validasi jawaban benar/salah (termasuk penggantian soal baru saat salah) identik dengan layar alarm sesungguhnya.

### FR-07 — Pemicuan Alarm Tepat Waktu & Tampilan di Atas Lockscreen
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Saat waktu jadwal tercapai, alarm berbunyi tepat waktu dan langsung menampilkan layar tantangan matematika penuh di atas layar terkunci.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Penjadwalan menggunakan `AlarmManager.setAlarmClock()` sehingga tetap berjalan saat perangkat berada dalam *Doze mode*.
  2. `AlarmReceiver` segera menjalankan `AlarmRingingService` (Foreground Service) dengan notifikasi prioritas tinggi bertipe `fullScreenIntent`.
  3. Layar tantangan menyalakan layar perangkat dan tampil langsung di atas *lockscreen* (`setShowWhenLocked(true)` dan `setTurnScreenOn(true)`) tanpa mengharuskan pengguna membuka kunci layar terlebih dahulu.

### FR-08 — Alur Penyelesaian Tantangan, Keypad Custom & Penalti Salah
- **Fase:** Fase 1 (MVP)
- **Deskripsi:** Pengguna menjawab soal menggunakan keypad angka kustom besar di layar; jawaban benar memajukan progres, sedangkan jawaban salah langsung mengganti soal baru.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Layar tantangan menampilkan waktu saat ini, label alarm, indikator progres (misal `Soal 1 dari 3`), ekspresi soal, kotak jawaban, dan keypad angka kustom (`0–9`, tombol Hapus/Backspace, tombol Konfirmasi/Submit) tanpa memunculkan keyboard sistem (*IME*).
  2. Keypad tidak menyertakan tombol tanda minus (`-`) maupun titik desimal (`.`) karena seluruh jawaban dijamin bilangan bulat positif.
  3. Jika jawaban yang dikirim **benar** dan masih ada soal tersisa, progres bertambah 1 dan soal baru ditampilkan.
  4. Jika jawaban yang dikirim **benar** pada soal terakhir (`N/N`), `AlarmRingingService` berhenti segera (audio & getar mati, *WakeLock* dilepas), jadwal berikutnya dihitung ulang, dan layar tantangan tertutup.
  5. Jika jawaban yang dikirim **salah**, layar memicu umpan balik visual (efek getar/merah singkat pada kotak jawaban) dan haptik, mengosongkan input, progres **tidak** bertambah, dan **soal langsung diganti dengan soal baru**.

### FR-09 — Kebijakan Snooze Opsional Terbatas
- **Fase:** Fase 2
- **Deskripsi:** Pengguna dapat mengatur per alarm apakah Snooze dinonaktifkan sepenuhnya (`0`) atau diizinkan hingga batas maksimal `2` kali per sesi alarm (dengan durasi default, misal 5 menit, dapat dikonfigurasi).
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Jika batas Snooze alarm adalah `0`, tombol Snooze tidak ditampilkan pada layar alarm berbunyi.
  2. Jika batas Snooze `1` atau `2`, tombol Snooze menampilkan sisa jatah (misal `Snooze (2 tersisa)`).
  3. Menekan Snooze menghentikan audio/getar sementara, menjadwalkan pemicuan ulang setelah durasi Snooze, menyimpan counter `snoozeCountUsed` secara persisten, dan menutup layar tantangan sementara.
  4. Ketika `snoozeCountUsed == maxSnoozeCount`, tombol Snooze hilang/terkunci sehingga pengguna wajib menyelesaikan soal matematika.

### FR-10 — Audio Fade-In 30 Detik & Volume Minimum Terkunci
- **Fase:** Fase 2
- **Deskripsi:** Audio alarm menggunakan stream `STREAM_ALARM` dengan volume naik bertahap selama 30 detik dan penguncian batas volume minimum selama sesi berbunyi.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Saat alarm mulai berbunyi, gain audio naik secara mulus (linier/logaritmik) dari volume rendah (misal 15%) menuju volume target selama **30 detik**.
  2. Selama `AlarmRingingService` aktif, penekanan tombol *Volume Down* fisik atau penurunan volume `STREAM_ALARM` di bawah ambang minimum yang ditetapkan (misal 60% atau sesuai konfigurasi floor) segera dideteksi dan dikembalikan ke batas minimum tersebut.
  3. Setelah alarm di-*dismiss* atau *snoozed*, volume `STREAM_ALARM` perangkat dikembalikan ke level semula sebelum alarm berbunyi.

### FR-11 — Batas Durasi 15 Menit & Status Missed Alarm
- **Fase:** Fase 2
- **Deskripsi:** Jika pengguna tidak menyelesaikan soal maupun menekan Snooze dalam 15 menit sejak alarm berbunyi, alarm berhenti otomatis dan ditandai sebagai *Missed Alarm*.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Timer internal di `AlarmRingingService` menghitung durasi berbunyi aktif hingga tepat **15 menit** (900 detik).
  2. Ketika batas 15 menit tercapai, audio dan getaran berhenti total, *WakeLock* dilepas, layanan foreground dihentikan, dan notifikasi persisten `"Alarm Terlewat (Missed Alarm) — [Waktu & Label]"` ditampilkan.
  3. Jadwal pengulangan berikutnya tetap dijadwalkan (atau alarm *one-shot* dinonaktifkan) sesuai FR-02.

### FR-12 — Proteksi Anti-Cheat & Re-Trigger Pasca Force-Close
- **Fase:** Fase 2
- **Deskripsi:** Mencegah pengguna mem-bypass alarm melalui tombol Back, tombol darurat, atau menutup aplikasi dari daftar *Recent Apps*.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Tidak ada tombol darurat (*emergency dismiss*) di layar alarm berbunyi.
  2. Menekan tombol *Back* (fisik maupun gestur) pada layar tantangan diblokir dan tidak menutup aktivitas.
  3. Status sesi alarm aktif (`activeAlarmId`, `remainingQuestions`, `snoozeCountUsed`, `startedAtEpochMs`) disimpan persisten sebelum layar dibuka.
  4. Apabila pengguna menyingkirkan aplikasi dari *Recent Apps* (`onTaskRemoved`) atau proses aplikasi terhenti saat sesi masih aktif (dan belum melewati batas 15 menit), sistem segera menjadwalkan *re-trigger* otomatis (dalam `<= 5–10 detik`) untuk membunyikan ulang alarm dan memunculkan kembali layar tantangan dengan progres sisa soal yang persisten.

### FR-13 — Pemulihan Jadwal Pasca Reboot & Perubahan Waktu
- **Fase:** Fase 2
- **Deskripsi:** Seluruh alarm aktif otomatis dijadwalkan ulang setelah perangkat dinyalakan ulang atau terjadi perubahan jam/zona waktu sistem.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. `BootReceiver` mendengarkan `ACTION_BOOT_COMPLETED`, `ACTION_LOCKED_BOOT_COMPLETED` (jika didukung), `ACTION_TIME_CHANGED`, dan `ACTION_TIMEZONE_CHANGED`.
  2. Dalam `< 10 detik` setelah broadcast diterima, seluruh alarm dengan `isEnabled = true` di Room DB dihitung ulang waktu pemicuannya dan didaftarkan kembali ke `AlarmManager`.
  3. Jika terdapat sesi alarm yang terputus akibat restart saat masih dalam rentang aktif (< 15 menit), sistem memicu ulang alarm tersebut segera setelah boot selesai.

### FR-14 — Layar Pemeriksaan Izin Android & Panduan Battery Optimization
- **Fase:** Fase 2
- **Deskripsi:** Aplikasi menyediakan layar diagnostik izin terpadu agar pengguna dapat memverifikasi seluruh izin kritis Android 8–15 dan menonaktifkan pembatasan baterai OEM.
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Memeriksa dan menampilkan status aktual (`Aktif` / `Perlu Tindakan`) untuk:
     - Exact Alarm (`canScheduleExactAlarms()` pada Android 12+ / API 31+).
     - Full-Screen Intent (`canUseFullScreenIntent()` pada Android 14+ / API 34+).
     - Notifikasi (`POST_NOTIFICATIONS` pada Android 13+ / API 33+).
     - Pengecualian Optimasi Baterai (`isIgnoringBatteryOptimizations()`).
  2. Setiap item yang belum aktif menyediakan tombol aksi langsung menuju dialog izin atau halaman Settings sistem yang tepat.
  3. Menyediakan bagian panduan ringkas langkah *Battery Optimization / Auto-Start* umum untuk OEM Android.
  4. Jika ada izin kritis yang belum diberikan, banner peringatan muncul di layar utama daftar alarm.

### FR-15 — Riwayat Bangun (Wake-Up History)
- **Fase:** Fase 3
- **Deskripsi:** Mencatat dan menampilkan riwayat setiap sesi alarm yang telah berakhir (baik *Dismissed* maupun *Missed Alarm*).
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Setiap sesi alarm yang berakhir menyimpan satu rekaman di tabel riwayat Room DB berisi: referensi alarm/label, waktu jadwal, waktu selesai, durasi penyelesaian (detik), level kesulitan, total jawaban salah, jumlah snooze terpakai, dan status akhir (`DISMISSED` atau `MISSED`).
  2. Layar Riwayat menampilkan daftar kronologis terbaru-ke-terlama beserta ringkasan sederhana (misal total bangun berhasil, rata-rata waktu penyelesaian, dan jumlah *Missed Alarm*).

### FR-16 — Export & Import Backup Lokal (JSON)
- **Fase:** Fase 3
- **Deskripsi:** Pengguna dapat mengekspor konfigurasi alarm ke file JSON lokal dan mengimpornya kembali melalui *Storage Access Framework* (SAF).
- **Kriteria Penerimaan (Acceptance Criteria):**
  1. Export menghasilkan file `.json` berversi skema (`schemaVersion`) berisi daftar alarm lengkap melalui `ACTION_CREATE_DOCUMENT`.
  2. Import membaca file `.json` melalui `ACTION_OPEN_DOCUMENT`, memvalidasi struktur/tipe data sebelum menulis ke Room DB, dan menampilkan pesan error yang jelas jika file rusak/tidak valid tanpa menghapus data lama.
  3. Setelah import berhasil, seluruh alarm aktif yang terimpor langsung dijadwalkan ulang pada `AlarmManager`.

---

## 2. Kebutuhan Non-Fungsional (Non-Functional Requirements)

| ID | Kategori | Spesifikasi Kebutuhan | Kriteria Penerimaan Terukur |
|---|---|---|---|
| **NFR-01** | **Keandalan & Akurasi Waktu** | Alarm harus berbunyi tepat waktu meski perangkat berada dalam *Doze mode* atau layar mati berjam-jam. | Deviasi pemicuan `< 5 detik` dari waktu target pada uji *Doze mode* (`adb shell dumpsys deviceidle force-idle`); 100% alarm aktif pulih setelah reboot. |
| **NFR-02** | **Kinerja & Latensi UI** | Aplikasi harus responsif saat dibuka maupun saat layar tantangan muncul mendadak. | Cold start `< 1,5 detik`; layar tantangan muncul `< 1 detik` setelah broadcast diterima; respons tekan tombol keypad `< 50 ms`; rendering stabil `60 fps` tanpa *dropped frames* berat. |
| **NFR-03** | **Offline-First & Privasi** | Aplikasi beroperasi 100% lokal tanpa akses jaringan. | `AndroidManifest.xml` **tidak mendeklarasikan** izin `android.permission.INTERNET` maupun `ACCESS_NETWORK_STATE`; 0 permintaan jaringan keluar; seluruh data berada di direktori internal aplikasi (Room DB). |
| **NFR-04** | **Kompatibilitas SDK** | Mendukung rentang versi Android yang disepakati tanpa crash lintas API level. | Kompilasi bersih dengan `minSdk = 26` (Android 8.0) dan `targetSdk = 35` (Android 15); seluruh API bersyarat (API 31, 33, 34, 35) dilindungi pemeriksaan `Build.VERSION.SDK_INT`. |
| **NFR-05** | **Ergonomi & Aksesibilitas** | Layar alarm nyaman digunakan dalam kondisi gelap dan setengah sadar. | Menggunakan tema **Material 3 Dark-first** (latar gelap/AMOLED); ukuran target sentuh setiap tombol keypad minimal `64dp × 64dp`; rasio kontras teks ekspresi soal minimal `7:1` (WCAG AAA) dan teks umum minimal `4,5:1` (WCAG AA). |
| **NFR-06** | **Efisiensi Baterai & Resource** | Aplikasi tidak boleh boros baterai saat idle maupun meninggalkan kebocoran *WakeLock*. | `0` *WakeLock* aktif saat tidak ada alarm berbunyi; seluruh *WakeLock*, `MediaPlayer`, `AudioFocus`, dan `Vibrator` dilepas dalam `< 1 detik` saat alarm selesai, *snoozed*, atau *timeout* 15 menit. |
| **NFR-07** | **Integritas Data & Konkurensi** | Perubahan konfigurasi, benturan alarm, dan penutupan paksa tidak merusak state lokal. | Operasi baca/tulis database bersifat atomik lewat Room Transaction; jika dua alarm dijadwalkan pada menit yang sama, sistem memproses secara deterministik (antrean berurutan / penggabungan tanpa crash atau tumpang tindih dua `MediaPlayer`). |
| **NFR-08** | **Keterujian (Testability)** | Logika inti terpisah dari kerangka kerja Android agar mudah diuji otomatis. | `MathQuestionGenerator` dan kalkulator jadwal waktu berada di layer domain pure Kotlin dengan cakupan unit test `>= 95%`; lulus uji fuzz `10.000` soal per level kesulitan dengan `0` hasil `<= 0`, `0` desimal, dan `0` exception. |

---

## 3. Matriks Edge Cases Kritis

| Skenario Edge Case | Perilaku Sistem yang Diharuskan |
|---|---|
| **Dua alarm aktif jatuh pada waktu persis sama** | Hanya satu sesi `AlarmRingingService` yang aktif; alarm kedua masuk antrean atau mengambil tingkat kesulitan/jumlah soal tertinggi tanpa memutar dua audio bertumpuk. |
| **Pengguna sedang menelepon saat alarm berbunyi** | Layanan mendeteksi `AudioManager.MODE_IN_CALL`, menurunkan volume dering alarm secara terkendali atau menunda penuh layar agar tidak memutus panggilan darurat, namun tetap menampilkan notifikasi alarm aktif. |
| **Perangkat menggunakan headset/Bluetooth saat alarm berbunyi** | Audio alarm diputar pada atribut `USAGE_ALARM` (Android secara native merutekan `USAGE_ALARM` ke speaker perangkat sekaligus perangkat audio tersambung agar tetap terdengar jika headset terlepas dari telinga). |
| **Pengguna menekan Home / Recent Apps saat soal tampil** | Notifikasi foreground persisten dengan `fullScreenIntent` tetap aktif, bunyi tidak berhenti, dan sistem memicu kembali layar tantangan atau mengingatkan secara berkala hingga soal diselesaikan atau batas 15 menit tercapai. |
| **Pengguna mengubah jam sistem mundur/maju manual** | `BootReceiver` menangkap `ACTION_TIME_CHANGED` / `ACTION_TIMEZONE_CHANGED` dan menghitung ulang seluruh `triggerAtMillis` alarm aktif dari Room DB. |
| **Perubahan Daylight Saving / Zona Waktu saat bepergian** | Alarm berbasis jam lokal (`hour`, `minute`) dijadwalkan ulang sesuai zona waktu lokal perangkat yang baru. |
