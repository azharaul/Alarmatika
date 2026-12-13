package com.alarmatika.app.ui.testchallenge

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.ui.components.MathKeypad
import com.alarmatika.app.ui.theme.AlarmatikaTextStyles
import com.alarmatika.app.ui.theme.AlarmatikaTheme
import com.alarmatika.app.ui.theme.AlarmatikaThemeDefaults
import kotlin.math.roundToInt

/**
 * Modal layar penuh untuk "Tes Soal" langsung dari Editor Alarm tanpa membunyikan audio alarm.
 * Memakai tema Dark AMOLED dan keypad angka kustom yang sama dengan layar alarm aktif.
 */
@Composable
fun TestChallengeModal(
    difficulty: DifficultyLevel,
    questionCount: Int,
    generator: MathQuestionGenerator,
    onDismiss: () -> Unit
) {
    val engine = remember(difficulty, questionCount) {
        TestChallengeEngine(
            generator = generator,
            difficulty = difficulty,
            totalQuestions = questionCount
        )
    }
    var uiState by remember(engine) { mutableStateOf(engine.state) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(uiState.feedbackTick, uiState.feedbackIsError) {
        if (uiState.feedbackIsError && uiState.feedbackTick > 0) {
            listOf(-18f, 18f, -12f, 12f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 45))
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        AlarmatikaTheme(forceAmoledDark = true) {
            val extendedColors = AlarmatikaThemeDefaults.extendedColors
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Header
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Tes soal tanpa audio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Level ${difficultyLabel(difficulty)}, soal ${
                                        (uiState.solvedCount + if (uiState.isCompleted) 0 else 1)
                                            .coerceAtMost(uiState.totalQuestions)
                                    } dari ${uiState.totalQuestions}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup Tes Soal",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { uiState.solvedCount.toFloat() / uiState.totalQuestions.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }

                    if (uiState.isCompleted) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extendedColors.success,
                                modifier = Modifier.height(64.dp)
                            )
                            Text(
                                text = "Latihan selesai",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${uiState.totalQuestions} soal berhasil diselesaikan (${uiState.wrongAttempts} salah).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Kembali ke Editor")
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    } else {
                        // Ekspresi & kotak jawaban
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "${uiState.currentQuestion.expression} =",
                                style = AlarmatikaTextStyles.mathExpression,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = 1.5.dp,
                                    color = when {
                                        uiState.feedbackIsError -> MaterialTheme.colorScheme.error
                                        uiState.currentInput.isNotEmpty() -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp, horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = uiState.currentInput.ifEmpty { "Ketik jawaban" },
                                        style = AlarmatikaTextStyles.answerDisplay,
                                        color = if (uiState.currentInput.isEmpty()) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }

                            Text(
                                text = uiState.feedbackMessage ?: "Jawaban salah akan langsung mengganti soal baru.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    uiState.feedbackIsError -> MaterialTheme.colorScheme.error
                                    uiState.feedbackMessage != null -> extendedColors.success
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center
                            )
                        }

                        MathKeypad(
                            onDigitClick = { digit -> uiState = engine.onDigit(digit) },
                            onBackspaceClick = { uiState = engine.onBackspace() },
                            onConfirmClick = {
                                engine.onConfirm()
                                uiState = engine.state
                            },
                            confirmEnabled = uiState.currentInput.isNotEmpty()
                        )
                    }
                }
            }
        }
    }
}

fun difficultyLabel(level: DifficultyLevel): String = when (level) {
    DifficultyLevel.MUDAH -> "Mudah"
    DifficultyLevel.SEDANG -> "Sedang"
    DifficultyLevel.SULIT -> "Sulit"
}

fun difficultyDescription(level: DifficultyLevel): String = when (level) {
    DifficultyLevel.MUDAH -> "Angka 1 sampai 15 (+, −)"
    DifficultyLevel.SEDANG -> "2 digit (+, −) dan ×, ÷ hingga 12×12"
    DifficultyLevel.SULIT -> "Campuran 2 langkah dan 2 digit × atau ÷"
}
