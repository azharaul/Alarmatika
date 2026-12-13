package com.alarmatika.app.domain.math

import com.alarmatika.app.domain.model.DifficultyLevel

data class MathQuestion(
    val expression: String,
    val expectedAnswer: Int,
    val difficulty: DifficultyLevel
) {
    init {
        require(expression.isNotBlank()) { "Ekspresi soal tidak boleh kosong" }
        require(expectedAnswer >= 1) {
            "Jawaban soal harus bilangan bulat positif (>= 1), ditemukan: $expectedAnswer"
        }
    }
}
