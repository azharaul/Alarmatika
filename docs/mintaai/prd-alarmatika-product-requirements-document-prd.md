---
id: spc_01M9QKZZKRB3882AYGVJ23GBHM
title: "Alarmatika — Product Requirements Document (PRD)"
type: prd
version: 1
status: approved
updated: 2026-12-13T11:53:14.667Z
---
# Product Requirements Document (PRD): Alarmatika

**Nama Proyek:** Alarmatika (`alarmatika`)  
**Platform:** Native Android (`minSdk = 26` / Android 8.0 — `targetSdk = 35` / Android 15)  
**Tech Stack:** Kotlin, Jetpack Compose, Room Database  
**Mode Operasi:** 100% Offline-First (Pemakaian Pribadi / Single-User)  
**Distribusi:** Sideload APK lokal melalui Android Studio / ADB  

---

## 1. Pernyataan Masalah (Problem Statement)

Aplikasi alarm bawaan Android umumnya hanya memerlukan satu ketukan atau geseran jari (*swipe*) untuk mematikan bunyi alarm. Kebiasaan refleks ini sering dilakukan pengguna dalam kondisi setengah sadar (*sleep inertia*), sehingga alarm mati tanpa benar-benar membangunkan pengguna dan berujung pada bangun kesiangan.

Di sisi lain, banyak aplikasi alarm berbasis tantangan (*mission alarm*) di Play Store dipenuhi iklan, langganan berbayar (*paywall*), kebutuhan akun/koneksi internet, atau telemetri latar belakang yang tidak diperlukan. Pengguna membutuhkan aplikasi alarm pribadi yang **100% offline, ringan, bebas gangguan, andal di sistem Android modern**, dan secara efektif memaksa aktivasi kognitif melalui penyelesaian soal matematika sederhana sebelum alarm dapat dimatikan.

---

## 2. Pengguna Target (Target User)

- **Profil Utama:** Pemilik perangkat Android (single-user / pemakaian pribadi) yang ingin membangun disiplin bangun tidur secara konsisten.
- **Karakteristik & Konteks Penggunaan:**
  - Mengoperasikan aplikasi dalam dua kondisi kontras: **kondisi sadar** (saat mengatur jadwal, memilih nada, dan menguji level soal) dan **kondisi baru bangun tidur di ruangan gelap** (mata sensitif terhadap cahaya terang, motorik halus belum optimal).
  - Mengutamakan privasi dan kemandirian penuh: tidak memerlukan sinkronisasi cloud, akun, atau koneksi internet.
  - Membangun dan memasang aplikasi langsung ke perangkat pribadi melalui sideload APK (Android Studio / ADB).

---

## 3. Tujuan Utama (Core Objectives)

1. **Aktivasi Kognitif Wajib Sebelum Dismiss:** Memastikan bunyi alarm hanya berhenti setelah pengguna menyelesaikan seluruh soal matematika yang dikonfigurasi dengan benar.
2. **Keandalan Penjadwalan & Anti-Cheat:** Menjamin alarm berbunyi tepat waktu meski perangkat berada dalam *Doze mode*, layar terkunci (*lockscreen*), setelah perangkat di-reboot, maupun saat pengguna mencoba mengakali alarm (mengecilkan volume atau menutup aplikasi secara paksa).
3. **Kenyamanan Visual & Ergonomi Bangun Tidur:** Menyediakan antarmuka *Material 3 Dark-first* (AMOLED-friendly) dengan keypad angka kustom berukuran besar yang mudah ditekan tanpa memunculkan keyboard sistem.
4. **Kemandirian 100% Offline:** Seluruh konfigurasi alarm, aset lokal, dan riwayat bangun tersimpan secara lokal menggunakan Room Database tanpa ketergantungan jaringan eksternal.

---

## 4. Cakupan Fungsional (Functional Scope)

### 4.1 Manajemen Alarm (MVP — Fase 1)
- **CRUD Alarm:** Membuat, melihat daftar, mengubah, mengaktifkan/menonaktifkan (*toggle*), dan menghapus alarm.
- **Penjadwalan Fleksibel:** Mendukung alarm sekali jalan (*one-shot*) maupun pengulangan harian berdasarkan hari tertentu (Senin–Minggu), lengkap dengan label kustom.
- **Konfigurasi Audio & Getar:** Memilih nada dering lokal dari perangkat (*RingtoneManager* / file audio lokal) serta opsi aktif/nonaktif getaran (*vibration*).

### 4.2 Mesin Tantangan Matematika (MVP — Fase 1)
- **Operasi Matematika:** Mendukung penjumlahan (`+`), pengurangan (`-`), perkalian (`×`), dan pembagian (`÷`).
- **Jaminan Bilangan Bulat Positif:** Setiap soal yang dihasilkan wajib memiliki jawaban akhir berupa **bilangan bulat positif** (`>= 1`, tanpa nilai negatif dan tanpa desimal/pecahan), sehingga keypad tidak membutuhkan tanda minus atau titik desimal.
- **3 Tingkat Kesulitan per Alarm:**
  - **Mudah:** Penjumlahan dan pengurangan dengan rentang operand `1–15` (hasil `>= 1`).
  - **Sedang:** Penjumlahan dan pengurangan 2 digit, serta perkalian dan pembagian habis dibagi hingga `12 × 12`.
  - **Sulit:** Operasi campuran 2 langkah (mengikuti urutan operasi/tanda kurung yang jelas) atau perkalian/pembagian 2 digit × 1–2 digit dengan hasil bulat positif.
- **Konfigurasi Jumlah Soal & Mekanisme Penalti:** Jumlah soal dapat diatur per alarm (default **3 soal**). Jawaban benar memajukan indikator progres (`1/3`, `2/3`, dst.); jawaban salah memicu umpan balik visual & haptik lalu **langsung mengganti soal dengan soal baru** agar pengguna tidak bisa menebak berulang pada soal yang sama.
- **Tombol Tes Soal:** Tersedia di layar buat/edit alarm agar pengguna dapat mencoba tingkat kesulitan dan kenyamanan keypad sebelum alarm dijadwalkan.

### 4.3 Perilaku Alarm, Audio & Anti-Cheat (Fase 1 & Fase 2)
- **Layar Alarm di Lockscreen:** Muncul otomatis di atas layar terkunci melalui *Full-Screen Intent* dan *Foreground Service* dengan desain *Material 3 Dark-first* (AMOLED-friendly) dan keypad angka kustom besar (`0–9`, hapus, konfirmasi).
- **Kebijakan Snooze Opsional:** Setiap alarm dapat menonaktifkan Snooze sepenuhnya atau mengizinkan Snooze dengan batas maksimal **2 kali** per sesi alarm.
- **Audio Fade-In & Volume Floor:** Volume alarm naik bertahap selama **30 detik** (*fade-in*). Selama alarm berbunyi, sistem memaksa volume pada `STREAM_ALARM` tetap berada di atas batas minimum yang ditentukan sehingga tidak dapat dibisukan lewat tombol volume.
- **Batas Durasi & Missed Alarm:** Jika tidak ada interaksi penyelesaian dalam **15 menit**, alarm berhenti otomatis dan dicatat sebagai **Missed Alarm** agar tidak menguras baterai saat perangkat ditinggal.
- **Proteksi Anti-Bypass:**
  - Tidak menyediakan tombol darurat (*emergency dismiss*) instan.
  - Memblokir tombol navigasi *Back* pada layar tantangan.
  - Menjadwalkan **re-trigger otomatis** apabila aplikasi ditutup paksa (*force-close* / *swipe from recents*) saat sesi alarm masih aktif.
  - Memulihkan dan menjadwalkan ulang seluruh alarm aktif secara otomatis setelah perangkat menyala kembali (*reboot* / `BOOT_COMPLETED`).

### 4.4 Pengecekan Izin & Panduan OEM (Fase 2)
- **Layar Status Izin Terpadu:** Memeriksa dan memandu pengguna mengaktifkan izin kritis Android 8–15 (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `POST_NOTIFICATIONS`).
- **Panduan Battery Optimization:** Menyediakan instruksi langkah demi langkah dan pintasan menuju pengaturan sistem untuk mengecualikan Alarmatika dari penghematan baterai agresif OEM.

### 4.5 Riwayat Bangun & Backup Lokal (Fase 3)
- **Riwayat Bangun (*Wake-Up History*):** Mencatat setiap sesi alarm yang selesai (waktu berbunyi, waktu selesai, durasi penyelesaian, jumlah jawaban salah, status *Snoozed* / *Missed Alarm*).
- **Export/Import Backup Lokal:** Mengekspor dan mengimpor seluruh konfigurasi alarm dalam format file **JSON lokal** melalui *Storage Access Framework* (SAF) untuk migrasi atau pencadangan perangkat tanpa cloud.

---

## 5. Di Luar Cakupan (Non-Goals)

- **Sinkronisasi Cloud, Autentikasi & Backend:** Tidak ada login, server, API eksternal, analitik/telemetri jarak jauh, maupun iklan.
- **Multi-User & Kolaborasi:** Aplikasi dirancang murni untuk satu pengguna pada perangkat pribadi.
- **Misi Non-Matematika:** Tidak mencakup misi barcode/QR, goyang HP (*shake*), foto objek, atau langkah kaki pada seluruh fase yang direncanakan.
- **Tombol Bypass Darurat Instan:** Tidak ada jalur pintas satu klik untuk mematikan alarm tanpa menyelesaikan soal (penyesuaian kesulitan hanya dilakukan saat alarm tidak berbunyi).
- **Integrasi Wearable & Distribusi Play Store:** Tidak menargetkan Wear OS atau rilis publik Google Play Store (cukup sideload APK pribadi).
- **Widget Layar Utama pada MVP:** Tidak menjadi bagian dari MVP Fase 1–2.

---

## 6. Metrik Keberhasilan (Success Metrics)

Karena aplikasi ditujukan untuk pemakaian pribadi, keberhasilan diukur dari keandalan teknis dan efektivitas perilaku:

| Kategori | Metrik | Target Keberhasilan |
|---|---|---|
| **Keandalan Penjadwalan** | Ketepatan waktu pemicuan alarm (termasuk dalam *Doze mode*) | Deviasi `< 5 detik` dari waktu target pada 100% jadwal uji |
| **Ketahanan Sistem** | Pemulihan jadwal setelah perangkat di-reboot | 100% alarm aktif terjadwal ulang otomatis pasca reboot |
| **Efektivitas Anti-Cheat** | Pemblokiran bypass volume & pemulihan pasca *swipe/force-close* | Volume tidak pernah turun di bawah floor; re-trigger aktif dalam `<= 10 detik` bila app ditutup saat berbunyi |
| **Kualitas Math Engine** | Validitas soal yang dihasilkan pada semua level | 100% hasil bilangan bulat positif (`>= 1`), 0 pembagian desimal/bagi nol pada seluruh unit test |
| **Ergonomi & Stabilitas** | Tingkat crash & responsivitas layar tantangan di lockscreen | `0` crash pada alur alarm kritis; layar muncul `< 1 detik` setelah pemicuan |
| **Efektivitas Pribadi** | Rasio bangun tanpa mematikan HP / tidur kembali (Fase 3) | >= 90% alarm berstatus *Dismissed* (bukan *Missed Alarm*) dalam pemakaian harian 30 hari |

---

## 7. Risiko & Strategi Mitigasi (Risks)

| Risiko | Dampak | Strategi Mitigasi |
|---|---|---|
| **Pembatasan Latar Belakang OEM Agresif** (Xiaomi HyperOS/MIUI, Samsung, OPPO, Vivo mematikan service/receiver) | Tinggi — alarm gagal berbunyi atau re-trigger terhambat | Menggunakan `AlarmManager.setAlarmClock()` (prioritas tertinggi di Android), `ForegroundService` bertipe `mediaPlayback`/`shortService` yang sesuai, serta layar khusus pemeriksaan izin & panduan pengecualian *Battery Optimization*. |
| **Perubahan Izin Ketat di Android 14–15** (`USE_FULL_SCREEN_INTENT` & `SCHEDULE_EXACT_ALARM` tidak otomatis diberikan saat sideload) | Tinggi — layar soal tidak muncul otomatis di lockscreen | Mendeteksi status izin secara proaktif di layar utama & layar Cek Izin, menampilkan banner peringatan, serta menyediakan tombol pintasan langsung ke halaman pengaturan sistem terkait. |
| **Force-Stop Sistem (Settings > Force Stop)** membatalkan semua alarm terjadwal pada level OS | Sedang — keterbatasan keras Android tidak bisa dicegah total | Menangani *swipe-from-recents* dan *task removal* (`onTaskRemoved`) lewat penjadwalan ulang *re-trigger* otomatis segera; mendokumentasikan batas OS untuk *System Force Stop* secara transparan. |
| **File Nada Dering Lokal Dihapus atau Tidak Dapat Diakses** | Sedang — alarm berbunyi tanpa suara | Menyediakan fallback otomatis ke nada alarm default sistem (`Settings.System.DEFAULT_ALARM_ALERT_URI`) dan/atau nada bawaan terbundel dalam aplikasi (`res/raw`) jika URI lokal gagal dimuat. |
| **Perangkat Ditinggal Saat Alarm Berbunyi** | Sedang — suara mengganggu lingkungan & menguras baterai | Menerapkan batas durasi otomatis **15 menit** yang menghentikan audio, melepaskan *WakeLock*, dan mencatat kejadian sebagai **Missed Alarm**. |
| **Soal Level Sulit Terlalu Berat Saat Baru Bangun** | Rendah–Sedang — frustrasi pengguna karena tanpa tombol darurat instan | Menyediakan tombol **Tes Soal** di layar konfigurasi agar pengguna menguji langsung kelayakan level dan jumlah soal sebelum menyimpannya, serta membatasi struktur operasi campuran maksimal 2 langkah dengan angka yang tetap dapat dihitung secara mental. |
