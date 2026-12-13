---
title: "ADR-01: Native Android (Kotlin + Jetpack Compose + Room) dibanding Cross-Platform"
tags:
  - mintaai
  - adr
  - alarmatika
updated: 2026-12-13T11:53:51.087Z
---

# ADR-01: Native Android (Kotlin + Jetpack Compose + Room) dibanding Cross-Platform

- **Status:** Approved
- **Project:** Alarmatika
- **Recorded:** 2026-12-13

## Context

Aplikasi alarm anti-cheat bergantung berat pada API sistem Android tingkat rendah seperti AlarmManager exact alarm, Full-Screen Intent di lockscreen, Foreground Service, dan kontrol volume STREAM_ALARM.

## Decision

Menggunakan stack native Android penuh dengan Kotlin, Jetpack Compose (Material 3), Room Database, dan Hilt pada minSdk 26 hingga targetSdk 35.

## Consequences

Memberikan keandalan maksimum, cold start lockscreen < 1 detik, dan dukungan penuh izin Android 12–15 tanpa overhead bridge; tidak portabel ke iOS sesuai cakupan pribadi Android-only.
