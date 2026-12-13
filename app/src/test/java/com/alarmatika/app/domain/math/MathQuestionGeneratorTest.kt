package com.alarmatika.app.domain.math

import com.alarmatika.app.domain.model.DifficultyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathQuestionGeneratorTest {

    @Test
    fun fuzzTest_tenThousandIterationsPerLevel_guaranteesPositiveIntegerExactDivisionAndNoConsecutiveDuplicates() {
        val generator = MathQuestionGenerator(Random(20261213L))
        val iterationsPerLevel = 10_000

        for (level in DifficultyLevel.entries) {
            var previousExpression: String? = null
            val seenOperators = mutableSetOf<String>()

            repeat(iterationsPerLevel) { idx ->
                val question = generator.generate(level, previousExpression)

                assertEquals("Level harus konsisten", level, question.difficulty)
                assertTrue(
                    "[$level #$idx] Jawaban harus >= 1, ditemukan ${question.expectedAnswer} untuk '${question.expression}'",
                    question.expectedAnswer >= 1
                )
                assertNotEquals(
                    "[$level #$idx] Tidak boleh ada duplikasi soal berturut-turut: '${question.expression}'",
                    previousExpression,
                    question.expression
                )

                val evaluated = evaluateStrictPositiveIntegerExpression(question.expression)
                assertEquals(
                    "[$level #$idx] Evaluasi independen tidak cocok untuk '${question.expression}'",
                    evaluated,
                    question.expectedAnswer
                )

                val tokens = question.expression.split(" ")
                val ops = tokens.filterIndexed { i, _ -> i % 2 == 1 }
                seenOperators.addAll(ops)

                when (level) {
                    DifficultyLevel.MUDAH -> {
                        assertEquals("MUDAH harus 1 operasi", 3, tokens.size)
                        val a = tokens[0].toInt()
                        val b = tokens[2].toInt()
                        assertTrue("MUDAH operand a di 1..15: $a", a in 1..15)
                        assertTrue("MUDAH operand b di 1..15: $b", b in 1..15)
                        assertTrue("MUDAH hanya + atau -: ${tokens[1]}", tokens[1] == "+" || tokens[1] == "-")
                    }
                    DifficultyLevel.SEDANG -> {
                        assertEquals("SEDANG harus 1 operasi", 3, tokens.size)
                        assertTrue("SEDANG operator valid", tokens[1] in setOf("+", "-", "×", "÷"))
                        if (tokens[1] == "×") {
                            assertTrue(tokens[0].toInt() in 2..12)
                            assertTrue(tokens[2].toInt() in 2..12)
                        }
                        if (tokens[1] == "÷") {
                            assertTrue(tokens[2].toInt() in 2..12)
                            assertTrue(question.expectedAnswer in 2..12)
                        }
                    }
                    DifficultyLevel.SULIT -> {
                        assertTrue(
                            "SULIT harus 1 atau 2 operasi (3 atau 5 token)",
                            tokens.size == 3 || tokens.size == 5
                        )
                    }
                }

                previousExpression = question.expression
            }

            when (level) {
                DifficultyLevel.MUDAH -> assertEquals(setOf("+", "-"), seenOperators)
                DifficultyLevel.SEDANG -> assertEquals(setOf("+", "-", "×", "÷"), seenOperators)
                DifficultyLevel.SULIT -> assertEquals(setOf("+", "-", "×", "÷"), seenOperators)
            }
        }
    }

    @Test
    fun fallbackUniqueQuestion_triggersWhenRandomConstantlyRepeats() {
        val constantRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
        }
        val generator = MathQuestionGenerator(constantRandom)

        val firstMudah = generator.generate(DifficultyLevel.MUDAH)
        val secondMudah = generator.generate(DifficultyLevel.MUDAH, firstMudah.expression)
        val thirdMudah = generator.generate(DifficultyLevel.MUDAH, secondMudah.expression)
        assertNotEquals(firstMudah.expression, secondMudah.expression)
        assertNotEquals(secondMudah.expression, thirdMudah.expression)

        val firstSedang = generator.generate(DifficultyLevel.SEDANG)
        val secondSedang = generator.generate(DifficultyLevel.SEDANG, firstSedang.expression)
        val thirdSedang = generator.generate(DifficultyLevel.SEDANG, secondSedang.expression)
        assertNotEquals(firstSedang.expression, secondSedang.expression)
        assertNotEquals(secondSedang.expression, thirdSedang.expression)

        val firstSulit = generator.generate(DifficultyLevel.SULIT)
        val secondSulit = generator.generate(DifficultyLevel.SULIT, firstSulit.expression)
        val thirdSulit = generator.generate(DifficultyLevel.SULIT, secondSulit.expression)
        assertNotEquals(firstSulit.expression, secondSulit.expression)
        assertNotEquals(secondSulit.expression, thirdSulit.expression)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mathQuestion_rejectsZeroAnswer() {
        MathQuestion(expression = "5 - 5", expectedAnswer = 0, difficulty = DifficultyLevel.MUDAH)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mathQuestion_rejectsNegativeAnswer() {
        MathQuestion(expression = "3 - 7", expectedAnswer = -4, difficulty = DifficultyLevel.MUDAH)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mathQuestion_rejectsBlankExpression() {
        MathQuestion(expression = "   ", expectedAnswer = 5, difficulty = DifficultyLevel.MUDAH)
    }

    /**
     * Evaluator independen dengan prioritas standar (× dan ÷ lebih tinggi dari + dan -).
     * Menggagalkan tes bila terjadi pembagian dengan nol atau pembagian tidak habis dibagi.
     */
    private fun evaluateStrictPositiveIntegerExpression(expression: String): Int {
        val tokens = expression.split(" ")
        require(tokens.size >= 3 && tokens.size % 2 == 1) { "Format ekspresi tidak valid: $expression" }

        val values = mutableListOf(tokens[0].toInt())
        val ops = mutableListOf<String>()

        var i = 1
        while (i < tokens.size) {
            val op = tokens[i]
            val rhs = tokens[i + 1].toInt()
            when (op) {
                "×" -> {
                    val lhs = values.removeAt(values.lastIndex)
                    values.add(lhs * rhs)
                }
                "÷" -> {
                    require(rhs != 0) { "Pembagian dengan nol pada ekspresi: $expression" }
                    val lhs = values.removeAt(values.lastIndex)
                    require(lhs % rhs == 0) {
                        "Pembagian menghasilkan desimal ($lhs ÷ $rhs) pada ekspresi: $expression"
                    }
                    values.add(lhs / rhs)
                }
                "+", "-" -> {
                    ops.add(op)
                    values.add(rhs)
                }
                else -> error("Operator tidak dikenal: $op")
            }
            i += 2
        }

        var result = values[0]
        for (j in ops.indices) {
            val rhs = values[j + 1]
            result = when (ops[j]) {
                "+" -> result + rhs
                "-" -> result - rhs
                else -> error("Operator tidak dikenal: ${ops[j]}")
            }
        }
        return result
    }
}
