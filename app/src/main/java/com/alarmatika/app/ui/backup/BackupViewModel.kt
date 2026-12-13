package com.alarmatika.app.ui.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alarmatika.app.data.backup.LocalBackupManager
import com.alarmatika.app.domain.backup.BackupImportResult
import com.alarmatika.app.domain.repository.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class BackupFeedback(
    val message: String,
    val isError: Boolean
)

data class BackupUiState(
    val totalAlarmCount: Int = 0,
    val activeAlarmCount: Int = 0,
    val isBusy: Boolean = false,
    val feedback: BackupFeedback? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    alarmRepository: AlarmRepository,
    private val localBackupManager: LocalBackupManager
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val feedback = MutableStateFlow<BackupFeedback?>(null)

    val uiState: StateFlow<BackupUiState> = combine(
        alarmRepository.observeAlarms(),
        isBusy,
        feedback
    ) { alarms, busy, status ->
        BackupUiState(
            totalAlarmCount = alarms.size,
            activeAlarmCount = alarms.count { it.isEnabled },
            isBusy = busy,
            feedback = status
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BackupUiState()
    )

    fun exportToUri(uri: Uri) {
        if (isBusy.value) return
        viewModelScope.launch {
            isBusy.value = true
            feedback.value = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = appContext.contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat membuka file tujuan untuk menulis backup.")
                    stream.use { output ->
                        localBackupManager.exportToOutputStream(output).getOrThrow()
                    }
                }
            }
            feedback.value = result.fold(
                onSuccess = { exportedCount ->
                    BackupFeedback(
                        message = "$exportedCount alarm berhasil diekspor ke file backup JSON lokal.",
                        isError = false
                    )
                },
                onFailure = { error ->
                    BackupFeedback(
                        message = error.message ?: "Gagal menyimpan file backup JSON.",
                        isError = true
                    )
                }
            )
            isBusy.value = false
        }
    }

    fun importFromUri(uri: Uri) {
        if (isBusy.value) return
        viewModelScope.launch {
            isBusy.value = true
            feedback.value = null
            val importResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = appContext.contentResolver.openInputStream(uri)
                    if (stream == null) {
                        BackupImportResult.Failure("Tidak dapat membaca file backup yang dipilih.")
                    } else {
                        stream.use { input ->
                            localBackupManager.importFromInputStream(input)
                        }
                    }
                }.getOrElse { error ->
                    BackupImportResult.Failure(
                        error.message ?: "Gagal membuka atau membaca file backup yang dipilih."
                    )
                }
            }
            feedback.value = when (importResult) {
                is BackupImportResult.Success -> BackupFeedback(
                    message = "${importResult.restoredCount} alarm berhasil dipulihkan dan ${importResult.scheduledCount} alarm aktif langsung dijadwalkan ulang.",
                    isError = false
                )
                is BackupImportResult.Failure -> BackupFeedback(
                    message = importResult.reason,
                    isError = true
                )
            }
            isBusy.value = false
        }
    }

    companion object {
        fun suggestedBackupFilename(today: LocalDate = LocalDate.now()): String {
            val stamp = today.format(DateTimeFormatter.BASIC_ISO_DATE)
            return "alarmatika-backup-$stamp.json"
        }
    }
}
