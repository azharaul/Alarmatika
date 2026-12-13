package com.alarmatika.app.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class AlarmListUiState(
    val alarms: List<Alarm> = emptyList(),
    val nextAlarmCountdown: String? = null,
    val nextAlarmTime: String? = null,
    val nextAlarmLabel: String? = null,
    val isLoading: Boolean = true
)

@HiltViewModel
class AlarmListViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmScheduler: AlarmScheduler,
    private val nextTriggerCalculator: NextTriggerCalculator
) : ViewModel() {

    private val tickEpochMs = MutableStateFlow(System.currentTimeMillis())
    private var lastDeletedAlarm: Alarm? = null

    val uiState: StateFlow<AlarmListUiState> = combine(
        alarmRepository.observeAlarms(),
        tickEpochMs
    ) { alarms, nowMs ->
        val enabled = alarms.filter { it.isEnabled }
        val nextPair = enabled
            .map { alarm ->
                alarm to nextTriggerCalculator.calculateNextTriggerEpochMs(alarm, nowMs)
            }
            .minByOrNull { it.second }

        AlarmListUiState(
            alarms = alarms,
            nextAlarmCountdown = nextPair?.let { (_, triggerMs) ->
                nextTriggerCalculator.formatCountdown(triggerMs, nowMs)
            },
            nextAlarmTime = nextPair?.first?.let { alarm ->
                String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)
            },
            nextAlarmLabel = nextPair?.first?.label?.takeIf { it.isNotBlank() },
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlarmListUiState()
    )

    fun refreshClock(nowMs: Long = System.currentTimeMillis()) {
        tickEpochMs.value = nowMs
    }

    fun toggleAlarm(alarm: Alarm, enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.setEnabled(alarm.id, enabled)
            val updated = alarm.copy(isEnabled = enabled, updatedAtEpochMs = System.currentTimeMillis())
            if (enabled) {
                alarmScheduler.schedule(updated)
            } else {
                alarmScheduler.cancel(alarm.id)
            }
            tickEpochMs.value = System.currentTimeMillis()
        }
    }

    fun deleteAlarm(alarm: Alarm) {
        lastDeletedAlarm = alarm
        viewModelScope.launch {
            alarmScheduler.cancel(alarm.id)
            alarmRepository.delete(alarm.id)
            tickEpochMs.value = System.currentTimeMillis()
        }
    }

    fun undoDelete() {
        val toRestore = lastDeletedAlarm ?: return
        lastDeletedAlarm = null
        viewModelScope.launch {
            val restoredId = alarmRepository.upsert(
                toRestore.copy(id = 0L, updatedAtEpochMs = System.currentTimeMillis())
            )
            if (toRestore.isEnabled) {
                alarmScheduler.schedule(toRestore.copy(id = restoredId))
            }
            tickEpochMs.value = System.currentTimeMillis()
        }
    }
}
