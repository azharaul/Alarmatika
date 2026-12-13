---
id: spc_01M9QM00AA4A0RE56K0716NQ42
title: "Alarmatika — UI/UX Design & User Flows Specification"
type: ui_ux
version: 1
status: approved
updated: 2026-12-13T11:53:15.402Z
---
# Spesifikasi Desain UI/UX & Alur Pengguna: Alarmatika

**Proyek:** Alarmatika (`alarmatika`)  
**Sistem Desain:** Material 3 (*Dark-First*, AMOLED-Friendly) — Jetpack Compose  
**Target Platform:** Android (`minSdk = 26` — `targetSdk = 35`, *Edge-to-Edge*)

---

## 1. Prinsip Desain & Bahasa Visual (Design Principles & Visual Language)

### 1.1 Prinsip Desain Inti
1. **Nyaman untuk Mata Baru Bangun (*AMOLED Dark-First*):** Ruangan tidur umumnya gelap; latar hitam pekat dan aksen hangat berintensitas terkendali mencegah silau mendadak tanpa mengorbankan keterbacaan angka.
2. **Nol Ambiguitas di Bawah *Sleep Inertia*:** Saat alarm berbunyi, layar hanya menampilkan informasi esensial: jam, progres soal, ekspresi matematika, input jawaban, dan keypad besar.
3. **Ergonomi Zona Ibu Jari (*Thumb-Zone First*):** Seluruh kontrol frekuensi tinggi (tombol keypad `0–9`, Hapus, Konfirmasi, FAB tambah alarm) ditempatkan pada 45% bagian bawah layar dengan target sentuh ekstra besar.
4. **Umpan Balik Seketika (*Multi-Sensory Feedback*):** Setiap ketukan keypad, jawaban benar, dan jawaban salah (yang mengganti soal baru) memberikan respons visual dan getaran haptik singkat yang tegas.

### 1.2 Palet Warna (Material 3 Dark-First & Light Support)
Layar manajemen mendukung tema sistem (default **Dark AMOLED**), sedangkan **`AlarmChallengeScreen` selalu memaksa Mode Gelap AMOLED** demi kenyamanan mata saat bangun tidur.

| Token Peran | Mode Gelap AMOLED (Default) | Mode Terang (Opsional Layar Utama) | Penggunaan Utama |
|---|---|---|---|
| `background` | `#000000` (True Black) | `#F8F9FC` | Latar utama layar tantangan & daftar alarm |
| `surfaceContainer` | `#12151C` | `#FFFFFF` | Kartu alarm, panel pengaturan, tombol angka keypad |
| `surfaceContainerHigh` | `#1D222D` | `#EEF1F6` | Tombol angka ditekan, chip aktif, field jawaban |
| `primary` | `#FFB74D` (Warm Amber) | `#B45309` | Aksen utama, tombol Konfirmasi (`✓`), switch aktif, highlight jam |
| `onPrimary` | `#1A1100` | `#FFFFFF` | Teks/ikon di atas `primary` |
| `onBackground` | `#F3F4F6` | `#111827` | Teks jam besar & ekspresi soal matematika |
| `onSurfaceVariant` | `#9CA3AF` | `#4B5563` | Label sekunder, hari tidak aktif, subteks |
| `success` | `#34D399` | `#059669` | Kilatan jawaban benar, indikator izin aktif |
| `error` | `#F87171` | `#DC2626` | Feedback jawaban salah, banner izin kritis, status *Missed Alarm* |
| `warning` | `#FBBF24` | `#D97706` | Peringatan Battery Optimization OEM |

### 1.3 Tipografi & Tata Ruang
- **Font Keluarga:** Sans-serif sistem Android (`Roboto` / `FontFamily.Default`) dengan fitur `fontFeatureSettings = "tnum"` (*tabular numerals*) pada seluruh jam, hitung mundur, dan ekspresi angka agar lebar karakter stabil.
- **Skala Tipografi Kunci:**
  - **Jam Kartu Alarm:** `36sp`, *Medium*, `tnum`.
  - **Ekspresi Soal Matematika:** `44sp–52sp` (menyesuaikan panjang ekspresi 2 langkah), *Bold*, `tnum`, *letter-spacing* lega (`+0.5sp`).
  - **Kotak Input Jawaban:** `40sp`, *SemiBold*, `tnum`, rata tengah.
  - **Angka Keypad Custom:** `28sp`, *SemiBold*.
  - **Heading Layar:** `22sp`, *SemiBold*; **Body:** `15sp–16sp`, *Regular*; **Badge/Chip:** `12sp–13sp`, *Medium*.
- **Grid & Radius:** Skala spasi kelipatan `8dp` (`8dp`, `16dp`, `24dp`); sudut kartu `20dp`; tombol keypad `20dp` (*rounded rectangle*) dengan jarak antar tombol `10dp–12dp`.

---

## 2. Arsitektur Informasi & Navigasi (Information Architecture & Navigation)

Aplikasi memisahkan dua konteks navigasi secara tegas: **Alur Manajemen (`MainActivity`)** dan **Alur Tantangan Terisolasi (`AlarmChallengeActivity`)**.

```mermaid
flowchart LR
    subgraph Main["MainActivity (Compose NavHost)"]
        List["Daftar Alarm (Home)"]
        Editor["Buat / Edit Alarm"]
        Test["Modal Tes Soal (Preview)"]
        Perm["Cek Izin & Panduan OEM"]
        Hist["Riwayat Bangun & Backup (Fase 3)"]
    end

    subgraph Lock["AlarmChallengeActivity (Lockscreen Terisolasi)"]
        Ring["Layar Alarm Berbunyi & Tantangan Matematika"]
    end

    List -->|FAB + / Tap Kartu| Editor
    Editor -->|Tombol Tes Soal| Test
    List -->|Ikon Perisai / Banner Izin| Perm
    List -->|Tab Riwayat - Fase 3| Hist
    Ring -.->|Selesai Semua Soal / Snooze / Timeout 15m| List
```

- **MVP (Fase 1–2):** Tidak memerlukan bottom navigation bar yang ramai; `AlarmListScreen` menjadi pusat utama dengan ikon aksi di *TopAppBar* menuju `PermissionHealthScreen`.
- **Fase 3:** Menambahkan *NavigationBar* ringkas 2 tab (`Alarm` dan `Riwayat`) serta akses `Backup Lokal (JSON)` dari layar Riwayat / menu pengaturan.

---

## 3. Layar Utama & Struktur Tata Letak (Key Screens & Layout Structure)

### 3.1 Daftar Alarm (`AlarmListScreen`)
1. **TopAppBar:** Judul `Alarmatika` + ikon status izin (berwarna hijau bila semua beres, atau titik merah/kuning bila ada izin kritis belum aktif).
2. **Banner Peringatan Izin (Kondisional):** Muncul tepat di bawah TopAppBar hanya jika salah satu izin kritis (`Exact Alarm`, `Full-Screen Intent`, `Notifikasi`, atau `Battery Optimization`) belum aktif, dengan tombol `"Perbaiki"`.
3. **Header Hitung Mundur:** Teks ringkas seperti `"Alarm berikutnya dalam 6 jam 18 menit"` (atau `"Tidak ada alarm aktif"`).
4. **Daftar Kartu Alarm (`LazyColumn`):** Tiap kartu berisi:
   - Kiri atas: Waktu besar (`05:30`) + label opsional (`Bangun Kerja`).
   - Kiri bawah: Ringkasan hari (`Sen, Sel, Rab, Kam, Jum` atau `Sekali`) + chip ringkas tantangan (`Sedang • 3 soal`) + indikator snooze (`Snooze maks 2x` / `Tanpa Snooze`).
   - Kanan: `Switch` aktif/nonaktif + menu hapus / *swipe-to-delete* dengan *Snackbar Undo*.
5. **Floating Action Button (FAB):** Tombol bulat besar `+` di kanan bawah untuk menambah alarm baru.

### 3.2 Buat / Edit Alarm (`AlarmEditorScreen`)
1. **TopAppBar:** Tombol `Batal` (kiri), judul `Alarm Baru` / `Edit Alarm`, tombol `Simpan` (kanan).
2. **Pemilih Waktu:** Wheel / Dial Time Picker besar di bagian atas.
3. **Jadwal & Label:** Baris 7 chip hari lingkaran (`S S R K J S M`) + input teks label opsional.
4. **Kartu Konfigurasi Tantangan Matematika:**
   - *Segmented Button* 3 opsi: `Mudah`, `Sedang`, `Sulit` beserta 1 baris contoh soal dinamis di bawahnya (misal `"Contoh: 14 × 6 = ?"`).
   - *Stepper* Jumlah Soal (`-` `[ 3 ]` `+`, rentang `1–10`).
   - Tombol sekunder menonjol **`Tes Soal`** untuk langsung membuka pratinjau keypad & soal sesuai pilihan saat ini.
5. **Kartu Audio & Getaran:** Pemilih nada dering lokal (menampilkan nama nada terpilih + tombol play/stop pratinjau), *Switch* Getar, dan slider batas volume minimum (*Volume Floor*).
6. **Kartu Kebijakan Snooze:** *Segmented Button* `Mati | Maks 1x | Maks 2x` + pemilih durasi snooze (misal `5 mnt`, `10 mnt`) bila tidak `Mati`.
7. **Aksi Hapus (khusus mode Edit):** Tombol teks merah `Hapus Alarm` di bagian paling bawah.

### 3.3 Layar Alarm Berbunyi & Tantangan Matematika (`AlarmChallengeScreen`)
Dirancang 100% *true black* (`#000000`), terkunci vertikal (*portrait*), tanpa *system keyboard*:
1. **Area Atas (20% tinggi):** Jam saat ini (`05:30`), label alarm, dan *LinearProgressIndicator* + teks progres (`Soal 1 dari 3`).
2. **Area Tengah (30% tinggi):**
   - Kartu ekspresi matematika besar ber kontras tinggi (misal `(12 × 4) - 9 = ?`).
   - Kotak tampilan input jawaban (misal `39`) dengan *cursor* berkedip halus, pesan umpan balik singkat saat salah (`"Salah! Soal baru dimuat"`).
   - Tombol **Snooze** berukuran sedang (muncul **hanya** jika `snoozeCountUsed < maxSnoozeCount`, bertuliskan `"Snooze 5 mnt (2 tersisa)"`). Tidak ada tombol *Skip* atau *Emergency Dismiss*.
3. **Area Bawah — Keypad Angka Kustom (50% tinggi):**
   - Grid 4 baris × 3 kolom memenuhi lebar layar:
     - Baris 1: `1` `2` `3`
     - Baris 2: `4` `5` `6`
     - Baris 3: `7` `8` `9`
     - Baris 4: `⌫` (Hapus, tekan lama hapus semua) | `0` | `✓` (Konfirmasi, warna `primary` Amber)
   - Tanpa tombol `-` dan tanpa tombol `.` karena semua jawaban dijamin bilangan bulat positif.

### 3.4 Layar Pengecekan Izin & Panduan OEM (`PermissionHealthScreen`)
- Daftar 4 kartu status dengan badge `Aktif` (hijau) / `Belum Aktif` (merah/kuning) dan tombol `Buka Pengaturan`:
  1. Alarm Tepat Waktu (`Exact Alarm`)
  2. Tampilan Layar Penuh di Lockscreen (`Full-Screen Intent`)
  3. Notifikasi Alarm (`Notifications`)
  4. Pengecualian Optimasi Baterai (`Unrestricted Battery`)
- Panel **Panduan Singkat Battery Optimization OEM** (dapat dilipat/buka) berisi instruksi umum agar sistem tidak mematikan layanan latar belakang.

### 3.5 Layar Riwayat Bangun & Backup Lokal (`HistoryScreen` — Fase 3)
- **Ringkasan Atas:** 3 kartu metrik kecil (`Total Bangun`, `Rata-rata Waktu`, `Missed Alarm`).
- **Daftar Log:** Tanggal, jam alarm, label, durasi penyelesaian, jumlah salah, badge status (`Selesai` hijau / `Missed` merah).
- **Seksi Backup Lokal (JSON):** Dua tombol jelas: `Ekspor Backup (.json)` dan `Impor Backup (.json)` beserta status terakhir ekspor/impor.

---

## 4. Alur Pengguna Langkah-demi-Langkah (Step-by-Step User Flows)

### Alur A — Pemakaian Pertama & Pemeriksaan Izin
1. Pengguna memasang APK dan membuka `Alarmatika`.
2. Jika izin kritis (Android 12–15) belum terpenuhi, banner peringatan tampil di `AlarmListScreen`.
3. Pengguna mengetuk `"Perbaiki"` -> masuk ke `PermissionHealthScreen`.
4. Pengguna mengetuk tombol pada tiap item yang berstatus `Belum Aktif` -> diarahkan ke dialog/halaman Settings Android -> kembali ke aplikasi.
5. Saat `onResume`, status izin diperbarui otomatis; ketika semua hijau, pengguna kembali ke `AlarmListScreen` tanpa banner peringatan.

### Alur B — Membuat Alarm & Menguji Tingkat Kesulitan (*Tes Soal*)
1. Dari `AlarmListScreen`, pengguna menekan FAB `+`.
2. Pengguna memilih waktu (`05:30`), hari (`Sen–Jum`), level (`Sedang`), jumlah soal (`3`), nada lokal, dan snooze (`Maks 2x`).
3. Pengguna mengetuk tombol **`Tes Soal`**.
4. Layar modal pratinjau tantangan muncul (tanpa audio alarm) menampilkan 3 soal level `Sedang` dengan keypad angka kustom yang sama persis.
5. Pengguna menguji menjawab benar dan salah (melihat soal berganti baru saat salah), lalu menutup mode tes dan mengetuk **`Simpan`**.
6. Alarm tersimpan di Room DB, terdaftar di `AlarmManager`, dan *Snackbar* menampilkan konfirmasi waktu hitung mundur (`"Alarm disetel untuk 7 jam 12 menit lagi"`).

### Alur C — Alarm Berbunyi, Tantangan Matematika & Edge Cases
1. Pada waktu target, `AlarmRingingService` aktif: volume naik bertahap (*fade-in* 30 detik), getaran berjalan, dan `AlarmChallengeActivity` muncul di atas lockscreen.
2. **Jalur Sukses:** Pengguna mengetik jawaban via keypad kustom lalu tekan `✓` -> kilatan hijau + haptik -> progres maju (`1/3` -> `2/3` -> `3/3`) -> setelah soal terakhir benar, audio/getar berhenti seketika, layar tertutup, dan jadwal berikutnya disetel.
3. **Jalur Jawaban Salah:** Pengguna mengirim angka salah -> kotak jawaban bergetar (animasi *shake* 250ms) dengan border merah + getar haptik tegas -> teks `"Salah! Soal baru dimuat"` -> input kosong dan **soal baru langsung muncul** tanpa menambah progres.
4. **Jalur Snooze:** Jika jatah snooze tersisa, pengguna menekan `Snooze` -> bunyi berhenti sementara, counter snooze bertambah, layar tertutup, dan alarm berbunyi kembali setelah durasi snooze dengan jatah berkurang 1.
5. **Jalur Anti-Cheat (Force-Close / Volume Down):** Jika pengguna menekan *Volume Down*, volume ditahan di batas floor; jika tombol *Back* ditekan, diabaikan; jika aplikasi disapu dari *Recent Apps*, alarm otomatis terpicu kembali dalam beberapa detik dengan sisa soal dan sisa snooze tetap terjaga.
6. **Jalur Timeout 15 Menit:** Jika tidak terselesaikan selama 15 menit, audio berhenti otomatis, layar tertutup, dan notifikasi `"Alarm Terlewat (Missed Alarm)"` muncul.

### Alur D — Backup & Restore JSON Lokal (Fase 3)
1. Pengguna membuka menu Backup Lokal -> menekan `Ekspor Backup (.json)` -> pemilih file sistem (SAF) terbuka -> pengguna memilih lokasi penyimpanan -> pesan sukses tampil.
2. Untuk memulihkan, pengguna menekan `Impor Backup (.json)` -> memilih file `.json` -> aplikasi memvalidasi skema -> dialog konfirmasi ringkas menampilkan jumlah alarm yang akan diimpor -> konfirmasi -> seluruh alarm tersimpan dan otomatis dijadwalkan ulang.

---

## 5. Status Komponen Interaktif (Interactive Component States)

| Layar / Komponen | Empty State | Loading State | Error State | Success State |
|---|---|---|---|---|
| **Daftar Alarm** | Ilustrasi ikon jam minimal + teks `"Belum ada alarm"` + tombol `"Buat Alarm Pertama"`. | *Skeleton shimmer* 2–3 kartu ringan (`< 200ms` dari Room). | Pesan *Snackbar* jika gagal membaca/menulis DB dengan tombol `Coba Lagi`. | Daftar kartu terurut dengan header hitung mundur alarm aktif terdekat. |
| **Layar Tantangan Matematika** | Kotak input kosong menampilkan placeholder `"?"` abu-abu redup; tombol `✓` nonaktif saat input kosong. | Tidak ada spinner (generasi soal pure Kotlin `< 5ms`). | Animasi *shake* merah + haptik + ganti soal baru; batas digit input (maks 6 digit) mencegah overflow. | Kilatan border hijau singkat + transisi *fade/slide* ke soal berikutnya atau penutupan layar pada soal terakhir. |
| **Pemilih Nada Dering** | Menampilkan `"Nada Default Sistem"`. | Indikator kecil saat memuat pratinjau audio. | Banner kecil `"Nada tidak ditemukan, menggunakan nada default"` saat file lokal terhapus. | Menampilkan judul nada aktif dengan ikon speaker aktif saat dipratinjau. |
| **Layar Cek Izin** | N/A (selalu menampilkan 4 item izin utama). | Evaluasi instan saat `onResume`. | Kartu ber-outline merah/kuning + tombol aksi langsung ke Settings. | Badge hijau `"Semua Izin Siap"` di bagian atas layar. |
| **Riwayat & Backup (Fase 3)** | `"Belum ada riwayat bangun"` dengan penjelasan singkat. | Indikator progres modal saat proses baca/tulis file JSON besar. | Dialog error spesifik (`"File JSON tidak valid atau versi tidak didukung"`) tanpa mengubah data lama. | *Snackbar* `"Berhasil mengekspor/mengimpor X alarm"`. |

---

## 6. Aksesibilitas (WCAG & Touch Targets)

- **Kontras Warna:** Teks ekspresi matematika dan angka keypad pada latar `#000000` memiliki rasio kontras `> 15:1` (melampaui WCAG AAA `7:1`); seluruh teks sekunder dan badge mematuhi minimal WCAG AA (`>= 4,5:1`).
- **Ukuran Target Sentuh:**
  - Seluruh kontrol umum (Switch, Chip hari, ikon TopAppBar): minimal `48dp × 48dp`.
  - Seluruh tombol keypad pada `AlarmChallengeScreen`: minimal `64dp` tinggi dan lebar adaptif (`~96dp–112dp`), meminimalkan salah tekan saat jari masih kaku baru bangun tidur.
- **Dukungan Font Scaling & TalkBack:**
  - Ekspresi soal menggunakan *auto-sizing text* agar tetap terbaca utuh meski pengguna mengaktifkan skala font sistem hingga `150%`.
  - Setiap tombol ikon (`⌫`, `✓`, tombol hapus, ikon izin) dilengkapi `Modifier.semantics { contentDescription = ... }` berbahasa Indonesia yang jelas.
  - Tidak mengandalkan warna semata untuk status benar/salah atau status izin: selalu dikombinasikan dengan ikon, teks, dan umpan balik haptik (`HapticFeedbackType`).

---

## 7. Panduan Platform & Responsivitas Android (Platform & Responsive Guidelines)

- **Android 15 Edge-to-Edge (`targetSdk = 35`):** Mengaktifkan `enableEdgeToEdge()` pada `MainActivity` dan `AlarmChallengeActivity`, serta menerapkan `Modifier.safeDrawingPadding()` / `WindowInsets` agar jam atas tidak tertutup *camera cutout/notch* dan baris bawah keypad tidak bertabrakan dengan *gesture navigation bar*.
- **Kunci Orientasi pada Layar Tantangan:** `AlarmChallengeActivity` dikunci ke `portrait` (kecuali pada tablet/foldable bentang lebar) agar tata letak keypad tidak mendadak berputar dan berubah posisi saat pengguna meraih ponsel dalam posisi berbaring.
- **Adaptasi Ukuran Layar:**
  - **Layar Compact (`width <= 360dp`, tinggi pendek):** Mengurangi padding vertikal area atas secara proporsional dan mempertahankan tinggi minimum tombol keypad `60dp–64dp` agar seluruh layar tantangan tetap muat tanpa *scrolling*.
  - **Layar Besar / Foldable:** Membatasi lebar maksimum grid keypad (`widthIn(max = 420.dp)`) rata tengah agar jari tidak perlu menjangkau terlalu jauh.
- **Material 3 Native Patterns:** Memanfaatkan `TimePicker`, `SegmentedButton`, `ModalBottomSheet` / dialog Material 3, serta *Predictive Back Gesture* pada layar manajemen (sambil secara eksplisit memblokir *back navigation* via `BackHandler(enabled = true) {}` khusus di `AlarmChallengeActivity`).
