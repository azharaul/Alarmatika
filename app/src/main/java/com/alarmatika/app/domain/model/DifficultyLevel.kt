package com.alarmatika.app.domain.model

enum class DifficultyLevel {
    MUDAH,
    SEDANG,
    SULIT;

    companion object {
        fun fromNameOrDefault(
            value: String,
            default: DifficultyLevel = SEDANG
        ): DifficultyLevel = entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default
    }
}
