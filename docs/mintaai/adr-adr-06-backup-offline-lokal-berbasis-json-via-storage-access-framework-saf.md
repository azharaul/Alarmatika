---
id: spc_01M9QM13X8GN7E2VXRR22TD46B
title: "ADR-06: Backup Offline Lokal Berbasis JSON via Storage Access Framework (SAF)"
type: adr
version: 1
status: approved
updated: 2026-12-13T11:53:51.822Z
---
# ADR-06: Backup Offline Lokal Berbasis JSON via Storage Access Framework (SAF)

- **Status:** Approved
- **Project:** Alarmatika
- **Recorded:** 2026-12-13

## Context

Pengguna membutuhkan pencadangan/migrasi konfigurasi alarm tanpa cloud sekaligus mematuhi Scoped Storage Android 10–15 tanpa izin penyimpanan penuh.

## Decision

Menggunakan SAF (ACTION_CREATE_DOCUMENT / ACTION_OPEN_DOCUMENT) dengan format JSON berversi (schemaVersion = 1) yang diserialisasi oleh kotlinx.serialization dan divalidasi atomik sebelum import.

## Consequences

Mempertahankan isolasi 100% offline dan least privilege, dengan trade-off proses backup/restore dijalankan secara manual oleh pengguna.

