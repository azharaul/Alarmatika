package com.alarmatika.app.ui.testchallenge

import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.model.DifficultyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TestChallengeEngineTest {

    @Test
    fun wrongAnswer_immediatelyReplacesQuestionAndIncrementsWrongAttempts() {
        val engine = TestChallengeEngine(
            generator = MathQuestionGenerator(Random(42L)),
            difficulty = DifficultyLevel.SEDANG,
            totalQuestions = 3
        )
        val initialQuestion = engine.state.currentQuestion
        val wrongAnswer = initialQuestion.expectedAnswer + 7

        wrongAnswer.toString().forEach { engine.onDigit(it) }
        val outcome = engine.onConfirm()

        assertEquals(TestChallengeEngine.SubmissionOutcome.WrongReplaced, outcome)
        assertEquals(0, engine.state.solvedCount)
        assertEquals(1, engine.state.wrongAttempts)
        assertEquals("", engine.state.currentInput)
        assertTrue(engine.state.feedbackIsError)
        assertNotEquals(
            "Soal baru setelah jawaban salah tidak boleh identik dengan soal sebelumnya",
            initialQuestion.expression,
            engine.state.currentQuestion.expression
        )
    }

    @Test
    fun solvingAllQuestions_reachesCompletedStateCleanly() {
        val engine = TestChallengeEngine(
            generator = MathQuestionGenerator(Random(99L)),
            difficulty = DifficultyLevel.MUDAH,
            totalQuestions = 3
        )

        repeat(2) { index ->
            val answer = engine.state.currentQuestion.expectedAnswer.toString()
            answer.forEach { engine.onDigit(it) }
            val outcome = engine.onConfirm()
            assertEquals(TestChallengeEngine.SubmissionOutcome.CorrectContinue, outcome)
            assertEquals(index + 1, engine.state.solvedCount)
            assertFalse(engine.state.isCompleted)
        }

        val finalAnswer = engine.state.currentQuestion.expectedAnswer.toString()
        finalAnswer.forEach { engine.onDigit(it) }
        val finalOutcome = engine.onConfirm()

        assertEquals(TestChallengeEngine.SubmissionOutcome.Completed, finalOutcome)
        assertEquals(3, engine.state.solvedCount)
        assertTrue(engine.state.isCompleted)
    }

    @Test
    fun inputGuard_rejectsLeadingZero_respectsMaxDigits_andSupportsBackspace() {
        val engine = TestChallengeEngine(
            generator = MathQuestionGenerator(Random(7L)),
            difficulty = DifficultyLevel.MUDAH,
            totalQuestions = 1
        )

        engine.onDigit('0')
        assertEquals("", engine.state.currentInput)

        "123456789".forEach { engine.onDigit(it) }
        assertEquals("123456", engine.state.currentInput)

        engine.onBackspace()
        assertEquals("12345", engine.state.currentInput)
    }
}
