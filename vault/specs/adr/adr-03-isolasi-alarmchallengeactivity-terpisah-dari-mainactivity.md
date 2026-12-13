---
title: "ADR-03: Isolasi AlarmChallengeActivity Terpisah dari MainActivity"
tags:
  - mintaai
  - adr
  - alarmatika
updated: 2026-12-13T11:53:51.386Z
---

# ADR-03: Isolasi AlarmChallengeActivity Terpisah dari MainActivity

- **Status:** Approved
- **Project:** Alarmatika
- **Recorded:** 2026-12-13

## Context

Layar tantangan harus muncul instan di atas lockscreen tanpa memberi akses ke back stack manajemen alarm untuk mematikan switch secara curang.

## Decision

Memisahkan AlarmChallengeActivity dengan atribut showWhenLocked, turnScreenOn, excludeFromRecents, launchMode=singleInstance, dan screenOrientation=portrait.

## Consequences

Mencegah bypass ke daftar alarm dari lockscreen dan menjaga posisi keypad stabil saat bangun tidur; membutuhkan sinkronisasi state melalui AlarmRingingService dan Room.
