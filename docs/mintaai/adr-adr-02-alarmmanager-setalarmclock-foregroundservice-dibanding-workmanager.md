---
id: spc_01M9QM1398AAAQFYSPHFSFM5FF
title: "ADR-02: AlarmManager.setAlarmClock() + ForegroundService dibanding WorkManager"
type: adr
version: 1
status: approved
updated: 2026-12-13T11:53:51.181Z
---
# ADR-02: AlarmManager.setAlarmClock() + ForegroundService dibanding WorkManager

- **Status:** Approved
- **Project:** Alarmatika
- **Recorded:** 2026-12-13

## Context

WorkManager bersifat deferrable dan dapat ditunda oleh Doze mode sehingga tidak cocok untuk pemicuan alarm tepat waktu.

## Decision

Menggunakan AlarmManager.setAlarmClock() sebagai pemicu utama dan AlarmRingingService (foregroundServiceType=mediaPlayback) untuk audio, getar, fade-in, dan timer 15 menit.

## Consequences

Alarm menembus Doze mode dengan deviasi < 5 detik dan menampilkan indikator alarm sistem, namun mewajibkan pengelolaan izin SCHEDULE_EXACT_ALARM/USE_EXACT_ALARM serta notifikasi foreground permanen saat berbunyi.

