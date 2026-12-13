package com.alarmatika.app.system.service

import com.alarmatika.app.domain.model.Alarm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveRingingAlarm(
    val alarm: Alarm,
    val startedAtEpochMs: Long,
    val solvedCount: Int = 0,
    val wrongAttempts: Int = 0,
    val snoozeCountUsed: Int = 0
)

@Singleton
class AlarmRingingStateHolder @Inject constructor() {
    private val _activeAlarm = MutableStateFlow<ActiveRingingAlarm?>(null)
    val activeAlarm: StateFlow<ActiveRingingAlarm?> = _activeAlarm.asStateFlow()

    fun setActive(state: ActiveRingingAlarm?) {
        _activeAlarm.value = state
    }

    fun updateProgress(solvedCount: Int, wrongAttempts: Int) {
        val current = _activeAlarm.value ?: return
        _activeAlarm.value = current.copy(
            solvedCount = solvedCount,
            wrongAttempts = wrongAttempts
        )
    }

    fun clear() {
        _activeAlarm.value = null
    }
}
