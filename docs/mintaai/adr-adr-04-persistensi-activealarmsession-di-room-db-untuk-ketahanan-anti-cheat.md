---
id: spc_01M9QM13K5QB3N6VBN84NM9C7P
title: "ADR-04: Persistensi ActiveAlarmSession di Room DB untuk Ketahanan Anti-Cheat"
type: adr
version: 1
status: approved
updated: 2026-12-13T11:53:51.510Z
---
# ADR-04: Persistensi ActiveAlarmSession di Room DB untuk Ketahanan Anti-Cheat

- **Status:** Approved
- **Project:** Alarmatika
- **Recorded:** 2026-12-13

## Context

State sesi yang hanya disimpan di memori Service atau ViewModel akan hilang dan me-reset sisa soal/snooze jika pengguna menutup paksa aplikasi atau proses dimatikan OS.

## Decision

Menyimpan sesi aktif (alarmId, status, startedAtEpochMs, solvedCount, snoozeCountUsed, originalAlarmVolume) di tabel Room active_alarm_sessions sebelum layar tantangan tampil.

## Consequences

Re-trigger pasca force-close atau reboot mempertahankan sisa soal, jatah snooze, dan sisa jendela timeout 15 menit secara konsisten dengan biaya I/O lokal sangat kecil.

