package com.alarmatika.app.ui.challenge

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.scheduler.SnoozePolicy
import com.alarmatika.app.system.scheduler.AlarmIntents
import com.alarmatika.app.system.service.ActiveRingingAlarm
import com.alarmatika.app.system.service.AlarmRingingService
import com.alarmatika.app.system.service.AlarmRingingStateHolder
import com.alarmatika.app.ui.components.MathKeypad
import com.alarmatika.app.ui.testchallenge.TestChallengeEngine
import com.alarmatika.app.ui.testchallenge.difficultyLabel
import com.alarmatika.app.ui.theme.AlarmatikaTextStyles
import com.alarmatika.app.ui.theme.AlarmatikaTheme
import com.alarmatika.app.ui.theme.AlarmatikaThemeDefaults
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Layar tantangan matematika terisolasi di atas lockscreen (AMOLED Dark, portrait,
 * tombol Back diblokir, tanpa tombol emergency dismiss instan, keypad angka kustom >= 64dp).
 */
@AndroidEntryPoint
class AlarmChallengeActivity : ComponentActivity() {

    @Inject lateinit var stateHolder: AlarmRingingStateHolder
    @Inject lateinit var mathQuestionGenerator: MathQuestionGenerator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockscreenWindow()

        // Blokir tombol Back penuh selama layar tantangan aktif (anti-cheat)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            AlarmatikaTheme(forceAmoledDark = true) {
                val activeAlarm by stateHolder.activeAlarm.collectAsStateWithLifecycle()
                var hasObservedActive by remember { mutableStateOf(activeAlarm != null) }

                LaunchedEffect(activeAlarm) {
                    if (activeAlarm != null) {
                        hasObservedActive = true
                    } else if (hasObservedActive) {
                        finishAndRemoveTask()
                    } else {
                        // Masa tenggang singkat bila Activity dibuka sistem saat service sedang memuat Room
                        delay(2_500L)
                        if (stateHolder.activeAlarm.value == null) {
                            finishAndRemoveTask()
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    activeAlarm?.let { active ->
                        AlarmChallengeContent(
                            active = active,
                            generator = mathQuestionGenerator,
                            onProgressChanged = { solved, wrong ->
                                val updateIntent = Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmIntents.ACTION_SERVICE_UPDATE_PROGRESS
                                    putExtra(AlarmIntents.EXTRA_SOLVED_COUNT, solved)
                                    putExtra(AlarmIntents.EXTRA_WRONG_ATTEMPTS, wrong)
                                }
                                startService(updateIntent)
                            },
                            onSolvedAll = {
                                val dismissIntent = Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmIntents.ACTION_SERVICE_DISMISS
                                }
                                startService(dismissIntent)
                            },
                            onSnooze = {
                                val snoozeIntent = Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmIntents.ACTION_SERVICE_SNOOZE
                                }
                                startService(snoozeIntent)
                            }
                        )
                    }
                }
            }
        }
    }

    private fun configureLockscreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Cegah tombol Volume Down membisukan alarm saat tantangan matematika berlangsung
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

@Composable
private fun AlarmChallengeContent(
    active: ActiveRingingAlarm,
    generator: MathQuestionGenerator,
    onProgressChanged: (solvedCount: Int, wrongAttempts: Int) -> Unit,
    onSolvedAll: () -> Unit,
    onSnooze: () -> Unit
) {
    val alarm = active.alarm
    val engine = remember(alarm.id, active.startedAtEpochMs) {
        TestChallengeEngine(
            generator = generator,
            difficulty = alarm.difficulty,
            totalQuestions = alarm.questionCount,
            initialSolvedCount = active.solvedCount,
            initialWrongAttempts = active.wrongAttempts
        )
    }
    var uiState by remember(engine) { mutableStateOf(engine.state) }
    var isActionInFlight by remember(alarm.id, active.startedAtEpochMs) { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    val extendedColors = AlarmatikaThemeDefaults.extendedColors

    LaunchedEffect(uiState.feedbackTick, uiState.feedbackIsError) {
        if (uiState.feedbackIsError && uiState.feedbackTick > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            listOf(-20f, 20f, -14f, 14f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 45))
            }
        }
    }

    val remainingSnoozes = SnoozePolicy.remainingSnoozes(alarm.maxSnoozeCount, active.snoozeCountUsed)
    val canSnooze = SnoozePolicy.canSnooze(alarm, active.snoozeCountUsed)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Bagian atas: Jam alarm, label, dan progres k/N
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute),
                    style = AlarmatikaTextStyles.clockCard,
                    color = MaterialTheme.colorScheme.primary
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Soal ${(uiState.solvedCount + 1).coerceAtMost(uiState.totalQuestions)} dari ${uiState.totalQuestions}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Level ${difficultyLabel(alarm.difficulty)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (alarm.label.isNotBlank()) {
                Text(
                    text = alarm.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

        // Bagian tengah: Ekspresi soal besar + kotak jawaban + pesan umpan balik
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
                        text = uiState.currentInput.ifEmpty { "Jawaban" },
                        style = AlarmatikaTextStyles.answerDisplay,
                        color = if (uiState.currentInput.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            Text(
                text = uiState.feedbackMessage ?: "Selesaikan semua soal untuk mematikan alarm.",
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    uiState.feedbackIsError -> MaterialTheme.colorScheme.error
                    uiState.feedbackMessage != null -> extendedColors.success
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )
        }

        // Bagian bawah: Opsional Snooze + Keypad angka kustom >= 64dp
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canSnooze) {
                OutlinedButton(
                    onClick = {
                        if (!isActionInFlight) {
                            isActionInFlight = true
                            onSnooze()
                        }
                    },
                    enabled = !isActionInFlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Tunda ${alarm.snoozeDurationMinutes} menit (sisa ${remainingSnoozes}x)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            MathKeypad(
                onDigitClick = { digit -> if (!isActionInFlight) uiState = engine.onDigit(digit) },
                onBackspaceClick = { if (!isActionInFlight) uiState = engine.onBackspace() },
                onConfirmClick = {
                    if (isActionInFlight) return@MathKeypad
                    val outcome = engine.onConfirm()
                    uiState = engine.state
                    when (outcome) {
                        TestChallengeEngine.SubmissionOutcome.CorrectContinue,
                        TestChallengeEngine.SubmissionOutcome.WrongReplaced -> {
                            onProgressChanged(uiState.solvedCount, uiState.wrongAttempts)
                        }
                        TestChallengeEngine.SubmissionOutcome.Completed -> {
                            isActionInFlight = true
                            onProgressChanged(uiState.solvedCount, uiState.wrongAttempts)
                            onSolvedAll()
                        }
                        TestChallengeEngine.SubmissionOutcome.IgnoredEmpty -> Unit
                    }
                },
                confirmEnabled = !isActionInFlight && uiState.currentInput.isNotEmpty()
            )
        }
    }
}
