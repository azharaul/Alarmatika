---
id: spc_01M9QM13RCPNYDBV9SEPK5N6YC
title: "ADR-05: MathQuestionGenerator Pure Kotlin dengan Jaminan Bilangan Bulat Positif"
type: adr
version: 1
status: approved
updated: 2026-12-13T11:53:51.675Z
---
# ADR-05: MathQuestionGenerator Pure Kotlin dengan Jaminan Bilangan Bulat Positif

- **Status:** Approved
- **Project:** Alarmatika
- **Recorded:** 2026-12-13

## Context

Soal dengan hasil negatif atau desimal memperumit keypad bangun tidur dan rawan bug pembagian nol atau pembulatan.

## Decision

Membangun generator soal di layer domain pure Kotlin menggunakan konstruksi terbalik untuk pembagian (dividend = divisor * quotient) dan penjaminan a > b untuk pengurangan sehingga seluruh jawaban selalu >= 1.

## Consequences

Keypad cukup memuat 0–9, Hapus, dan Konfirmasi dengan tombol ekstra besar (>= 64dp) serta dapat diverifikasi melalui 10.000+ fuzz test JVM dalam hitungan milidetik.

