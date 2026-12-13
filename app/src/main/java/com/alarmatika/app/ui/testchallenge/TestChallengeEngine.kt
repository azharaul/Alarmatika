package com.alarmatika.app.ui.testchallenge

import com.alarmatika.app.domain.math.MathQuestion
import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.model.DifficultyLevel

data class TestChallengeUiState(
    val difficulty: DifficultyLevel,
    val totalQuestions: Int,
    val solvedCount: Int,
    val wrongAttempts: Int,
    val currentQuestion: MathQuestion,
    val currentInput: String = "",
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
    val feedbackTick: Int = 0,
    val isCompleted: Boolean = false
)

/**
 * State machine murni untuk sesi pratinjau "Tes Soal" (dan dapat dipakai ulang oleh layar tantangan).
 * Tidak menyentuh audio alarm sama sekali.
 */
class TestChallengeEngine(
    private val generator: MathQuestionGenerator,
    difficulty: DifficultyLevel,
    totalQuestions: Int,
    initialSolvedCount: Int = 0,
    initialWrongAttempts: Int = 0
) {
    private var _state: TestChallengeUiState

    init {
        require(totalQuestions >= 1) { "totalQuestions minimal 1" }
        _state = TestChallengeUiState(
            difficulty = difficulty,
            totalQuestions = totalQuestions,
            solvedCount = initialSolvedCount.coerceIn(0, totalQuestions),
            wrongAttempts = initialWrongAttempts.coerceAtLeast(0),
            currentQuestion = generator.generate(difficulty),
            isCompleted = initialSolvedCount >= totalQuestions
        )
    }

    val state: TestChallengeUiState
        get() = _state

    fun onDigit(digit: Char): TestChallengeUiState {
        if (_state.isCompleted) return _state
        if (digit !in '0'..'9') return _state
        if (_state.currentInput.length >= MAX_INPUT_DIGITS) return _state
        // Hindari angka 0 di awal karena semua jawaban >= 1
        if (_state.currentInput.isEmpty() && digit == '0') return _state

        _state = _state.copy(
            currentInput = _state.currentInput + digit,
            feedbackMessage = null,
            feedbackIsError = false
        )
        return _state
    }

    fun onBackspace(): TestChallengeUiState {
        if (_state.isCompleted || _state.currentInput.isEmpty()) return _state
        _state = _state.copy(
            currentInput = _state.currentInput.dropLast(1),
            feedbackMessage = null,
            feedbackIsError = false
        )
        return _state
    }

    /**
     * Memeriksa jawaban.
     * - Benar: naikkan solvedCount; jika sudah mencapai totalQuestions -> selesai, jika belum -> soal baru.
     * - Salah: naikkan wrongAttempts, reset input, dan LANGSUNG ganti soal baru (anti-duplikat).
     */
    fun onConfirm(): SubmissionOutcome {
        if (_state.isCompleted) return SubmissionOutcome.Completed
        val parsed = _state.currentInput.toIntOrNull() ?: return SubmissionOutcome.IgnoredEmpty

        val current = _state.currentQuestion
        return if (parsed == current.expectedAnswer) {
            val nextSolved = _state.solvedCount + 1
            if (nextSolved >= _state.totalQuestions) {
                _state = _state.copy(
                    solvedCount = nextSolved,
                    currentInput = "",
                    feedbackMessage = "Semua soal selesai!",
                    feedbackIsError = false,
                    feedbackTick = _state.feedbackTick + 1,
                    isCompleted = true
                )
                SubmissionOutcome.Completed
            } else {
                val nextQuestion = generator.generate(_state.difficulty, current.expression)
                _state = _state.copy(
                    solvedCount = nextSolved,
                    currentQuestion = nextQuestion,
                    currentInput = "",
                    feedbackMessage = "Benar! Lanjut soal berikutnya.",
                    feedbackIsError = false,
                    feedbackTick = _state.feedbackTick + 1
                )
                SubmissionOutcome.CorrectContinue
            }
        } else {
            val replacement = generator.generate(_state.difficulty, current.expression)
            _state = _state.copy(
                wrongAttempts = _state.wrongAttempts + 1,
                currentQuestion = replacement,
                currentInput = "",
                feedbackMessage = "Salah — soal langsung diganti baru!",
                feedbackIsError = true,
                feedbackTick = _state.feedbackTick + 1
            )
            SubmissionOutcome.WrongReplaced
        }
    }

    sealed interface SubmissionOutcome {
        data object IgnoredEmpty : SubmissionOutcome
        data object CorrectContinue : SubmissionOutcome
        data object WrongReplaced : SubmissionOutcome
        data object Completed : SubmissionOutcome
    }

    companion object {
        const val MAX_INPUT_DIGITS = 6
    }
}
