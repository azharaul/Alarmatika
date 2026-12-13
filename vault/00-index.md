---
title: "Alarmatika Index"
tags:
  - mintaai
  - index
  - alarmatika
updated: 2026-12-13T11:53:15.993Z
---

# Alarmatika — Knowledge Vault Index

Saya ingin membuat aplikasi alarm di android, tapi ini unik karena untuk bisa mematikan alarmnya, user harus mengerjakan soal matematika sederhana (Perkalian, pembagian, etc), saya ingin ini offline karena hanya untuk pemakaian pribadi

## Approved Planning Documents

- [[specs/01-prd|Alarmatika — Product Requirements Document (PRD)]]
- [[specs/02-requirements|Alarmatika — Functional & Non-Functional Requirements]]
- [[specs/03-architecture|Alarmatika — System Architecture Specification]]
- [[specs/06-ui-ux|Alarmatika — UI/UX Design & User Flows Specification]]
- [[specs/04-tech-spec|Alarmatika — Technical Design Specification]]
- [[specs/05-roadmap|Alarmatika — Phased Implementation Roadmap]]

## Settled Discovery Decisions (Grill-Me)

- Nama proyek: Alarmatika (alarmatika) — aplikasi alarm Android 100% offline untuk pemakaian pribadi
- Tech Stack: Native Android menggunakan Kotlin, Jetpack Compose, dan Room Database
- Target SDK & Izin: minSdk 26 (Android 8.0) & targetSdk 35 (Android 15), lengkap dengan layar pemeriksaan izin (Exact Alarm, Full-Screen Intent, Notifications) dan panduan bypass Battery Optimization umum
- Mekanisme Soal Matematika: Operasi (+, -, ×, ÷), hasil selalu bilangan bulat positif (tanpa negatif/desimal), jumlah soal dapat diatur per alarm (default 3 soal), dan jawaban salah langsung mengganti soal baru
- Tingkat Kesulitan Soal: Mudah (1–15 untuk +, -); Sedang (2 digit +, - serta perkalian/pembagian bulat hingga 12×12); Sulit (operasi campuran 2 langkah atau perkalian/pembagian 2 digit × 1–2 digit)
- Snooze & Anti-Cheat: Snooze opsional (dapat dimatikan atau dibatasi maks 2x per alarm), volume alarm dikunci di batas minimum, dan re-trigger otomatis jika aplikasi ditutup paksa
- Audio & Batas Waktu: Volume fade-in bertahap selama 30 detik, otomatis berhenti dan dicatat sebagai 'Missed Alarm' setelah 15 menit tanpa interaksi, serta tanpa tombol darurat instan
- UI/UX & MVP: Desain Material 3 Dark-first (AMOLED-friendly) dengan keypad angka custom berukuran besar; MVP mencakup CRUD alarm, jadwal pengulangan harian, pemilihan nada dering lokal & getar, serta tombol tes soal
- Distribusi & Roadmap: Distribusi sideload APK via Android Studio/ADB dengan 3 fase: Fase 1 Core Alarm & Math Engine, Fase 2 Anti-Cheat/Reboot/Audio Polish, Fase 3 Riwayat Bangun & Export/Import Backup Lokal (JSON)
