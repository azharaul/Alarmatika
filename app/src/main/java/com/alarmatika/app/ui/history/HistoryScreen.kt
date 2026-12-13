package com.alarmatika.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alarmatika.app.domain.model.WakeUpHistory
import com.alarmatika.app.domain.model.WakeUpOutcome
import com.alarmatika.app.ui.testchallenge.difficultyLabel
import com.alarmatika.app.ui.theme.AlarmatikaTextStyles
import com.alarmatika.app.ui.theme.AlarmatikaThemeDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onGoToAlarms: () -> Unit,
    modifier: Modifier = Modifier,
    topActions: @Composable () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(
                    text = "Hapus semua riwayat",
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            text = {
                Text(
                    text = "Seluruh catatan riwayat bangun dan statistik pribadi akan dihapus dari perangkat ini.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearAllHistory()
                    }
                ) {
                    Text(
                        text = "Hapus semua",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Riwayat bangun",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    if (uiState.entries.isNotEmpty()) {
                        IconButton(onClick = { showClearDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Hapus semua riwayat",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    topActions()
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)
        ) {
            item(key = "stats_strip") {
                HistoryStatsStrip(stats = uiState.stats)
                Spacer(modifier = Modifier.height(24.dp))
            }

            if (!uiState.isLoading && uiState.entries.isEmpty()) {
                item(key = "empty_history") {
                    EmptyHistoryState(
                        onGoToAlarms = onGoToAlarms,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp)
                    )
                }
            } else if (uiState.entries.isNotEmpty()) {
                item(key = "log_header") {
                    Text(
                        text = "Catatan terbaru",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                itemsIndexed(
                    items = uiState.entries,
                    key = { _, item -> item.id }
                ) { index, entry ->
                    HistoryLogRow(entry = entry)
                    if (index < uiState.entries.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline,
                            thickness = 1.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStatsStrip(
    stats: HistorySummaryStats
) {
    val extendedColors = AlarmatikaThemeDefaults.extendedColors

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatColumn(
                value = stats.totalDismissed.toString(),
                label = "Total bangun",
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            VerticalDivider(
                color = MaterialTheme.colorScheme.outline,
                thickness = 1.dp
            )
            StatColumn(
                value = stats.averageDurationSeconds?.let { HistoryViewModel.formatDurationShort(it) }
                    ?: "0\u00A0dtk",
                label = "Rata-rata durasi",
                valueColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .weight(1.25f)
                    .padding(horizontal = 12.dp)
            )
            VerticalDivider(
                color = MaterialTheme.colorScheme.outline,
                thickness = 1.dp
            )
            StatColumn(
                value = stats.missedCount.toString(),
                label = "Terlewat",
                valueColor = if (stats.missedCount > 0) {
                    MaterialTheme.colorScheme.error
                } else {
                    extendedColors.success
                },
                modifier = Modifier
                    .weight(0.95f)
                    .padding(start = 12.dp)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = AlarmatikaTextStyles.statMetric,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoryLogRow(entry: WakeUpHistory) {
    val extendedColors = AlarmatikaThemeDefaults.extendedColors
    val isDismissed = entry.outcome == WakeUpOutcome.DISMISSED
    val statusColor = if (isDismissed) extendedColors.success else MaterialTheme.colorScheme.error
    val statusLabel = if (isDismissed) "Selesai" else "Terlewat"
    val completedText = remember(entry.completedAtEpochMs) {
        HistoryViewModel.formatCompletedTimestamp(entry.completedAtEpochMs)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(statusColor)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = entry.scheduledTimeText,
                        style = AlarmatikaTextStyles.historyTime,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (entry.alarmLabel.isNotBlank()) {
                        Text(
                            text = entry.alarmLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                    Text(
                        text = completedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCell(
                    label = "Durasi",
                    value = HistoryViewModel.formatDurationShort(entry.durationSeconds)
                )
                MetricCell(
                    label = "Salah",
                    value = "${entry.wrongAttempts}\u00A0kali"
                )
                MetricCell(
                    label = "Snooze",
                    value = "${entry.snoozeCountUsed}x"
                )
                MetricCell(
                    label = "Tantangan",
                    value = "${difficultyLabel(entry.difficulty)}, ${entry.questionCount}\u00A0soal"
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun EmptyHistoryState(
    onGoToAlarms: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = "Belum ada riwayat bangun",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Setiap alarm yang berhasil diselesaikan atau melewati batas 15 menit akan tercatat otomatis di sini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(onClick = onGoToAlarms) {
            Text("Lihat daftar alarm")
        }
    }
}
