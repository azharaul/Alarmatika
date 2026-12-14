package com.alarmatika.app.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject

data class AlarmEditorUiState(
    val alarmId: Long = 0L,
    val isEditMode: Boolean = false,
    val hour: Int = 6,
    val minute: Int = 0,
    val label: String = "",
    val repeatDaysMask: Int = 0,
    val difficulty: DifficultyLevel = DifficultyLevel.SEDANG,
    val questionCount: Int = Alarm.DEFAULT_QUESTION_COUNT,
    val maxSnoozeCount: Int = Alarm.DEFAULT_MAX_SNOOZE_COUNT,
    val snoozeDurationMinutes: Int = Alarm.DEFAULT_SNOOZE_DURATION_MINUTES,
    val ringtoneUri: String? = null,
    val vibrateEnabled: Boolean = true,
    val volumeFloorPercent: Int = Alarm.DEFAULT_VOLUME_FLOOR_PERCENT,
    val fadeInDurationSeconds: Int = Alarm.DEFAULT_FADE_IN_SECONDS,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val countdownPreview: String = "",
    val isLoaded: Boolean = false,
    val isSaved: Boolean = false
) {
    val isFadeInEnabled: Boolean
        get() = fadeInDurationSeconds > 0
}

@HiltViewModel
class AlarmEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val alarmRepository: AlarmRepository,
    private val alarmScheduler: AlarmScheduler,
    private val nextTriggerCalculator: NextTriggerCalculator,
    val mathQuestionGenerator: MathQuestionGenerator
) : ViewModel() {

    private val editingAlarmId: Long = savedStateHandle.get<Long>(ARG_ALARM_ID) ?: NEW_ALARM_ID

    private val _uiState = MutableStateFlow(defaultNewState())
    val uiState: StateFlow<AlarmEditorUiState> = _uiState.asStateFlow()
    private var isMutating: Boolean = false
    private var lastNonZeroFadeInSeconds: Int = Alarm.DEFAULT_FADE_IN_SECONDS

    init {
        if (editingAlarmId > 0L) {
            viewModelScope.launch {
                val existing = alarmRepository.getById(editingAlarmId)
                if (existing != null) {
                    if (existing.fadeInDurationSeconds > 0) {
                        lastNonZeroFadeInSeconds = existing.fadeInDurationSeconds
                            .coerceIn(1, Alarm.MAX_FADE_IN_SECONDS)
                    }
                    _uiState.value = AlarmEditorUiState(
                        alarmId = existing.id,
                        isEditMode = true,
                        hour = existing.hour,
                        minute = existing.minute,
                        label = existing.label,
                        repeatDaysMask = existing.repeatDaysMask,
                        difficulty = existing.difficulty,
                        questionCount = existing.questionCount,
                        maxSnoozeCount = existing.maxSnoozeCount,
                        snoozeDurationMinutes = existing.snoozeDurationMinutes,
                        ringtoneUri = existing.ringtoneUri,
                        vibrateEnabled = existing.vibrateEnabled,
                        volumeFloorPercent = existing.volumeFloorPercent,
                        fadeInDurationSeconds = existing.fadeInDurationSeconds,
                        createdAtEpochMs = existing.createdAtEpochMs,
                        countdownPreview = computeCountdown(
                            existing.hour,
                            existing.minute,
                            existing.repeatDaysMask
                        ),
                        isLoaded = true
                    )
                } else {
                    _uiState.update { it.copy(isLoaded = true) }
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    countdownPreview = computeCountdown(it.hour, it.minute, it.repeatDaysMask),
                    isLoaded = true
                )
            }
        }
    }

    private fun defaultNewState(): AlarmEditorUiState {
        val next = LocalTime.now().plusMinutes(5)
        return AlarmEditorUiState(
            hour = next.hour,
            minute = next.minute
        )
    }

    fun updateTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        _uiState.update {
            it.copy(
                hour = h,
                minute = m,
                countdownPreview = computeCountdown(h, m, it.repeatDaysMask)
            )
        }
    }

    fun updateLabel(label: String) {
        _uiState.update { it.copy(label = label.take(64)) }
    }

    fun toggleRepeatDay(dayOfWeek: DayOfWeek) {
        _uiState.update {
            val newMask = NextTriggerCalculator.toggleDay(it.repeatDaysMask, dayOfWeek)
            it.copy(
                repeatDaysMask = newMask,
                countdownPreview = computeCountdown(it.hour, it.minute, newMask)
            )
        }
    }

    fun setRepeatDaysMask(mask: Int) {
        val safeMask = mask and Alarm.ALL_DAYS_MASK
        _uiState.update {
            it.copy(
                repeatDaysMask = safeMask,
                countdownPreview = computeCountdown(it.hour, it.minute, safeMask)
            )
        }
    }

    fun updateDifficulty(difficulty: DifficultyLevel) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun updateQuestionCount(count: Int) {
        _uiState.update {
            it.copy(questionCount = count.coerceIn(Alarm.MIN_QUESTION_COUNT, Alarm.MAX_QUESTION_COUNT))
        }
    }

    fun updateMaxSnoozeCount(maxSnoozeCount: Int) {
        _uiState.update {
            it.copy(maxSnoozeCount = maxSnoozeCount.coerceIn(0, Alarm.MAX_SNOOZE_LIMIT))
        }
    }

    fun updateSnoozeDuration(minutes: Int) {
        _uiState.update { it.copy(snoozeDurationMinutes = minutes.coerceIn(1, 30)) }
    }

    fun updateRingtoneUri(uri: String?) {
        _uiState.update { it.copy(ringtoneUri = uri?.takeIf { s -> s.isNotBlank() }) }
    }

    fun updateVibrateEnabled(enabled: Boolean) {
        _uiState.update { it.copy(vibrateEnabled = enabled) }
    }

    fun updateVolumeFloorPercent(percent: Int) {
        _uiState.update {
            it.copy(volumeFloorPercent = percent.coerceIn(Alarm.MIN_VOLUME_FLOOR_PERCENT, 100))
        }
    }

    fun updateFadeInEnabled(enabled: Boolean) {
        _uiState.update { state ->
            if (enabled) {
                val restored = if (state.fadeInDurationSeconds > 0) {
                    state.fadeInDurationSeconds
                } else {
                    lastNonZeroFadeInSeconds.coerceIn(1, Alarm.MAX_FADE_IN_SECONDS)
                }
                state.copy(fadeInDurationSeconds = restored)
            } else {
                if (state.fadeInDurationSeconds > 0) {
                    lastNonZeroFadeInSeconds = state.fadeInDurationSeconds
                }
                state.copy(fadeInDurationSeconds = 0)
            }
        }
    }

    fun updateFadeInDuration(seconds: Int) {
        val clamped = seconds.coerceIn(0, Alarm.MAX_FADE_IN_SECONDS)
        if (clamped > 0) {
            lastNonZeroFadeInSeconds = clamped
        }
        _uiState.update { it.copy(fadeInDurationSeconds = clamped) }
    }

    fun saveAlarm(onSaved: () -> Unit = {}) {
        if (isMutating) return
        isMutating = true
        val state = _uiState.value
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val alarm = Alarm(
                    id = state.alarmId,
                    hour = state.hour,
                    minute = state.minute,
                    label = state.label.trim(),
                    repeatDaysMask = state.repeatDaysMask,
                    isEnabled = true,
                    difficulty = state.difficulty,
                    questionCount = state.questionCount,
                    maxSnoozeCount = state.maxSnoozeCount,
                    snoozeDurationMinutes = state.snoozeDurationMinutes,
                    ringtoneUri = state.ringtoneUri,
                    vibrateEnabled = state.vibrateEnabled,
                    volumeFloorPercent = state.volumeFloorPercent,
                    fadeInDurationSeconds = state.fadeInDurationSeconds,
                    createdAtEpochMs = if (state.isEditMode) state.createdAtEpochMs else now,
                    updatedAtEpochMs = now
                )
                val persistedId = alarmRepository.upsert(alarm)
                alarmScheduler.schedule(alarm.copy(id = persistedId))
                _uiState.update { it.copy(alarmId = persistedId, isSaved = true) }
                onSaved()
            } finally {
                isMutating = false
            }
        }
    }

    fun deleteAlarm(onDeleted: () -> Unit = {}) {
        if (isMutating) return
        val id = _uiState.value.alarmId
        if (id <= 0L) {
            onDeleted()
            return
        }
        isMutating = true
        viewModelScope.launch {
            try {
                alarmScheduler.cancel(id)
                alarmRepository.delete(id)
                onDeleted()
            } finally {
                isMutating = false
            }
        }
    }

    private fun computeCountdown(hour: Int, minute: Int, repeatDaysMask: Int): String {
        val now = System.currentTimeMillis()
        val next = nextTriggerCalculator.calculateNextTriggerEpochMs(hour, minute, repeatDaysMask, now)
        return nextTriggerCalculator.formatCountdown(next, now)
    }

    companion object {
        const val ARG_ALARM_ID = "alarmId"
        const val NEW_ALARM_ID = -1L
    }
}
