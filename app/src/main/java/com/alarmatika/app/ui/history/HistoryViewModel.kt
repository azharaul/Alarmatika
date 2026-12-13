package com.alarmatika.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alarmatika.app.domain.model.WakeUpHistory
import com.alarmatika.app.domain.model.WakeUpOutcome
import com.alarmatika.app.domain.repository.HistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

data class HistorySummaryStats(
    val totalDismissed: Int = 0,
    val averageDurationSeconds: Int? = null,
    val missedCount: Int = 0
)

data class HistoryUiState(
    val entries: List<WakeUpHistory> = emptyList(),
    val stats: HistorySummaryStats = HistorySummaryStats(),
    val isLoading: Boolean = true
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyRepository: HistoryRepository
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = historyRepository.observeHistory()
        .map { entries ->
            HistoryUiState(
                entries = entries,
                stats = computeHistoryStats(entries),
                isLoading = false
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HistoryUiState()
        )

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }

    companion object {
        private val INDONESIAN_LOCALE: Locale = Locale.forLanguageTag("id-ID")
        private val TIMESTAMP_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("d MMM, HH:mm", INDONESIAN_LOCALE)

        fun computeHistoryStats(entries: List<WakeUpHistory>): HistorySummaryStats {
            val dismissed = entries.filter { it.outcome == WakeUpOutcome.DISMISSED }
            val missedCount = entries.count { it.outcome == WakeUpOutcome.MISSED }
            val avgSeconds = if (dismissed.isEmpty()) {
                null
            } else {
                dismissed.map { it.durationSeconds.coerceAtLeast(0) }
                    .average()
                    .roundToInt()
            }
            return HistorySummaryStats(
                totalDismissed = dismissed.size,
                averageDurationSeconds = avgSeconds,
                missedCount = missedCount
            )
        }

        fun formatDurationShort(seconds: Int): String {
            val safe = seconds.coerceAtLeast(0)
            val mins = safe / 60
            val secs = safe % 60
            return when {
                mins == 0 -> "${secs}\u00A0dtk"
                secs == 0 -> "${mins}\u00A0mnt"
                else -> "${mins}\u00A0mnt ${secs}\u00A0dtk"
            }
        }

        fun formatCompletedTimestamp(
            epochMs: Long,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): String {
            return Instant.ofEpochMilli(epochMs)
                .atZone(zoneId)
                .format(TIMESTAMP_FORMATTER)
        }
    }
}
