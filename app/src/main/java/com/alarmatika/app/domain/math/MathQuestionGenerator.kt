package com.alarmatika.app.domain.math

import com.alarmatika.app.domain.model.DifficultyLevel
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Generator soal matematika pure Kotlin dengan kontrak ketat:
 * - Hasil jawaban SELALU bilangan bulat positif (>= 1), tanpa nilai 0, negatif, desimal, atau bagi-nol.
 * - Tidak pernah mengulang ekspresi yang sama persis secara berturut-turut bila [previousExpression] diberikan.
 *
 * Level:
 * - [DifficultyLevel.MUDAH]: Penjumlahan & pengurangan angka 1..15.
 * - [DifficultyLevel.SEDANG]: Penjumlahan & pengurangan 2 digit (10..99), serta perkalian & pembagian bulat hingga 12×12.
 * - [DifficultyLevel.SULIT]: Operasi campuran 2 langkah (aturan prioritas ×/÷ sebelum +/-) atau perkalian/pembagian 2 digit × 1–2 digit.
 */
@Singleton
class MathQuestionGenerator(
    private val random: Random
) {
    @Inject
    constructor() : this(Random.Default)

    fun generate(
        difficulty: DifficultyLevel,
        previousExpression: String? = null
    ): MathQuestion {
        var attempt = 0
        while (attempt < MAX_DUPLICATE_RETRIES) {
            val candidate = when (difficulty) {
                DifficultyLevel.MUDAH -> generateMudah()
                DifficultyLevel.SEDANG -> generateSedang()
                DifficultyLevel.SULIT -> generateSulit()
            }
            if (candidate.expression != previousExpression) {
                return candidate
            }
            attempt++
        }
        // Fallback deterministik jika sangat kebetulan bertabrakan berturut-turut
        return fallbackUniqueQuestion(difficulty, previousExpression)
    }

    private fun generateMudah(): MathQuestion {
        return if (random.nextBoolean()) {
            val a = random.nextInt(1, 16)
            val b = random.nextInt(1, 16)
            MathQuestion(
                expression = "$a + $b",
                expectedAnswer = a + b,
                difficulty = DifficultyLevel.MUDAH
            )
        } else {
            // Pastikan a > b sehingga a - b >= 1
            val a = random.nextInt(2, 16)
            val b = random.nextInt(1, a)
            MathQuestion(
                expression = "$a - $b",
                expectedAnswer = a - b,
                difficulty = DifficultyLevel.MUDAH
            )
        }
    }

    private fun generateSedang(): MathQuestion {
        return when (random.nextInt(4)) {
            0 -> {
                // 2-digit + 2-digit
                val a = random.nextInt(10, 100)
                val b = random.nextInt(10, 100)
                MathQuestion(
                    expression = "$a + $b",
                    expectedAnswer = a + b,
                    difficulty = DifficultyLevel.SEDANG
                )
            }
            1 -> {
                // 2-digit - 2-digit dengan hasil >= 1
                val a = random.nextInt(11, 100)
                val b = random.nextInt(10, a)
                MathQuestion(
                    expression = "$a - $b",
                    expectedAnswer = a - b,
                    difficulty = DifficultyLevel.SEDANG
                )
            }
            2 -> {
                // Perkalian hingga 12×12
                val a = random.nextInt(2, 13)
                val b = random.nextInt(2, 13)
                MathQuestion(
                    expression = "$a × $b",
                    expectedAnswer = a * b,
                    difficulty = DifficultyLevel.SEDANG
                )
            }
            else -> {
                // Pembagian habis dibagi hingga 12×12 (dividend = divisor * quotient)
                val divisor = random.nextInt(2, 13)
                val quotient = random.nextInt(2, 13)
                val dividend = divisor * quotient
                MathQuestion(
                    expression = "$dividend ÷ $divisor",
                    expectedAnswer = quotient,
                    difficulty = DifficultyLevel.SEDANG
                )
            }
        }
    }

    private fun generateSulit(): MathQuestion {
        return when (random.nextInt(6)) {
            0 -> {
                // 2-step: a × b + c
                val a = random.nextInt(3, 15)
                val b = random.nextInt(3, 13)
                val c = random.nextInt(5, 45)
                MathQuestion(
                    expression = "$a × $b + $c",
                    expectedAnswer = a * b + c,
                    difficulty = DifficultyLevel.SULIT
                )
            }
            1 -> {
                // 2-step: a × b - c (dengan a*b > c)
                val a = random.nextInt(4, 15)
                val b = random.nextInt(3, 13)
                val product = a * b
                val c = random.nextInt(2, product)
                MathQuestion(
                    expression = "$a × $b - $c",
                    expectedAnswer = product - c,
                    difficulty = DifficultyLevel.SULIT
                )
            }
            2 -> {
                // 2-step: a + b × c (prioritas × lebih tinggi dari +)
                val a = random.nextInt(5, 50)
                val b = random.nextInt(3, 13)
                val c = random.nextInt(3, 13)
                MathQuestion(
                    expression = "$a + $b × $c",
                    expectedAnswer = a + (b * c),
                    difficulty = DifficultyLevel.SULIT
                )
            }
            3 -> {
                // 2-step: (dividend ÷ divisor) ± c
                val divisor = random.nextInt(3, 13)
                val quotient = random.nextInt(6, 20)
                val dividend = divisor * quotient
                if (random.nextBoolean()) {
                    val c = random.nextInt(4, 40)
                    MathQuestion(
                        expression = "$dividend ÷ $divisor + $c",
                        expectedAnswer = quotient + c,
                        difficulty = DifficultyLevel.SULIT
                    )
                } else {
                    val c = random.nextInt(1, quotient)
                    MathQuestion(
                        expression = "$dividend ÷ $divisor - $c",
                        expectedAnswer = quotient - c,
                        difficulty = DifficultyLevel.SULIT
                    )
                }
            }
            4 -> {
                // Perkalian 2 digit × 1–2 digit
                val a = random.nextInt(12, 46)
                val b = random.nextInt(4, 19)
                MathQuestion(
                    expression = "$a × $b",
                    expectedAnswer = a * b,
                    difficulty = DifficultyLevel.SULIT
                )
            }
            else -> {
                // Pembagian bulat 2-3 digit ÷ 1–2 digit (hasil 2 digit)
                val divisor = random.nextInt(4, 19)
                val quotient = random.nextInt(11, 36)
                val dividend = divisor * quotient
                MathQuestion(
                    expression = "$dividend ÷ $divisor",
                    expectedAnswer = quotient,
                    difficulty = DifficultyLevel.SULIT
                )
            }
        }
    }

    private fun fallbackUniqueQuestion(
        difficulty: DifficultyLevel,
        previousExpression: String?
    ): MathQuestion {
        val primary = when (difficulty) {
            DifficultyLevel.MUDAH -> MathQuestion("7 + 8", 15, DifficultyLevel.MUDAH)
            DifficultyLevel.SEDANG -> MathQuestion("12 × 9", 108, DifficultyLevel.SEDANG)
            DifficultyLevel.SULIT -> MathQuestion("14 × 6 + 9", 93, DifficultyLevel.SULIT)
        }
        if (primary.expression != previousExpression) return primary
        return when (difficulty) {
            DifficultyLevel.MUDAH -> MathQuestion("9 + 6", 15, DifficultyLevel.MUDAH)
            DifficultyLevel.SEDANG -> MathQuestion("11 × 8", 88, DifficultyLevel.SEDANG)
            DifficultyLevel.SULIT -> MathQuestion("15 × 7 - 8", 97, DifficultyLevel.SULIT)
        }
    }

    companion object {
        private const val MAX_DUPLICATE_RETRIES = 16
    }
}
