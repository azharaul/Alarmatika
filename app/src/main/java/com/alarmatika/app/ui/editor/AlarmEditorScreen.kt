package com.alarmatika.app.ui.editor

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import com.alarmatika.app.ui.testchallenge.TestChallengeModal
import com.alarmatika.app.ui.testchallenge.difficultyDescription
import com.alarmatika.app.ui.testchallenge.difficultyLabel
import com.alarmatika.app.ui.theme.AlarmatikaTextStyles
import java.time.DayOfWeek
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlarmEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val previewPlayer = remember(context) { RingtonePreviewPlayer(context.applicationContext) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var showTestChallengeModal by remember { mutableStateOf(false) }

    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.stop() }
    }

    val systemRingtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            viewModel.updateRingtoneUri(pickedUri?.toString())
        }
    }

    val localAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.updateRingtoneUri(uri.toString())
        }
    }

    val timePickerState = rememberTimePickerState(
        initialHour = uiState.hour,
        initialMinute = uiState.minute,
        is24Hour = true
    )

    // Sinkronisasi awal saat data edit selesai dimuat dari Room
    LaunchedEffect(uiState.isLoaded, uiState.alarmId) {
        if (uiState.isLoaded) {
            timePickerState.hour = uiState.hour
            timePickerState.minute = uiState.minute
        }
    }

    LaunchedEffect(timePickerState.hour, timePickerState.minute) {
        if (uiState.isLoaded) {
            viewModel.updateTime(timePickerState.hour, timePickerState.minute)
        }
    }

    val ringtoneTitle = remember(uiState.ringtoneUri) {
        RingtonePreviewPlayer.resolveDisplayTitle(context, uiState.ringtoneUri)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditMode) "Edit Alarm" else "Alarm Baru",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        previewPlayer.stop()
                        onNavigateBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (uiState.isEditMode) {
                        IconButton(onClick = {
                            previewPlayer.stop()
                            viewModel.deleteAlarm(onDeleted = onNavigateBack)
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus Alarm",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    TextButton(onClick = {
                        previewPlayer.stop()
                        viewModel.saveAlarm(onSaved = onNavigateBack)
                    }) {
                        Text(
                            text = "Simpan",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pemilih Waktu
            EditorSectionCard(title = "Waktu Alarm") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(state = timePickerState)
                    if (uiState.countdownPreview.isNotBlank()) {
                        Text(
                            text = "Akan berbunyi ${uiState.countdownPreview}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Hari Pengulangan
            EditorSectionCard(title = "Jadwal Pengulangan") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = NextTriggerCalculator.isDaySelected(uiState.repeatDaysMask, day)
                        Surface(
                            onClick = { viewModel.toggleRepeatDay(day) },
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = NextTriggerCalculator.shortDayLabel(day),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.repeatDaysMask == 0,
                        onClick = { viewModel.setRepeatDaysMask(0) },
                        label = { Text("Sekali") }
                    )
                    FilterChip(
                        selected = uiState.repeatDaysMask == NextTriggerCalculator.MASK_WEEKDAYS,
                        onClick = { viewModel.setRepeatDaysMask(NextTriggerCalculator.MASK_WEEKDAYS) },
                        label = { Text("Hari kerja") }
                    )
                    FilterChip(
                        selected = uiState.repeatDaysMask == NextTriggerCalculator.MASK_EVERY_DAY,
                        onClick = { viewModel.setRepeatDaysMask(NextTriggerCalculator.MASK_EVERY_DAY) },
                        label = { Text("Setiap hari") }
                    )
                }
            }

            // Label
            EditorSectionCard(title = "Label Alarm") {
                OutlinedTextField(
                    value = uiState.label,
                    onValueChange = viewModel::updateLabel,
                    placeholder = { Text("Misal: Bangun Pagi / Kuliah") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Tantangan Matematika & Tombol Tes Soal
            EditorSectionCard(title = "Tantangan Matematika") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyLevel.entries.forEach { level ->
                            FilterChip(
                                selected = uiState.difficulty == level,
                                onClick = { viewModel.updateDifficulty(level) },
                                label = { Text(difficultyLabel(level)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Text(
                        text = difficultyDescription(uiState.difficulty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Jumlah Soal",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Rentang 1 sampai 10 soal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { viewModel.updateQuestionCount(uiState.questionCount - 1) },
                                enabled = uiState.questionCount > Alarm.MIN_QUESTION_COUNT
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi soal")
                            }
                            Text(
                                text = "${uiState.questionCount}",
                                style = AlarmatikaTextStyles.historyTime,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(min = 28.dp)
                            )
                            FilledTonalIconButton(
                                onClick = { viewModel.updateQuestionCount(uiState.questionCount + 1) },
                                enabled = uiState.questionCount < Alarm.MAX_QUESTION_COUNT
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah soal")
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            previewPlayer.stop()
                            isPreviewPlaying = false
                            showTestChallengeModal = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text("Tes Soal Sekarang (Tanpa Audio)")
                    }
                }
            }

            // Kebijakan Snooze & Volume Floor
            EditorSectionCard(title = "Snooze & Anti-Cheat Audio") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Batas Snooze",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Mati", 1 to "Maks 1x", 2 to "Maks 2x").forEach { (count, text) ->
                            FilterChip(
                                selected = uiState.maxSnoozeCount == count,
                                onClick = { viewModel.updateMaxSnoozeCount(count) },
                                label = { Text(text) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (uiState.maxSnoozeCount > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Durasi Snooze",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(5, 10, 15).forEach { mins ->
                                    FilterChip(
                                        selected = uiState.snoozeDurationMinutes == mins,
                                        onClick = { viewModel.updateSnoozeDuration(mins) },
                                        label = { Text("$mins mnt") }
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Batas Volume Minimum",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${uiState.volumeFloorPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.volumeFloorPercent.toFloat(),
                            onValueChange = { viewModel.updateVolumeFloorPercent(it.roundToInt()) },
                            valueRange = Alarm.MIN_VOLUME_FLOOR_PERCENT.toFloat()..100f,
                            steps = 13
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Volume Naik Bertahap (Fade-In)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (uiState.isFadeInEnabled) {
                                        "Naik pelan selama ${uiState.fadeInDurationSeconds} detik hingga penuh"
                                    } else {
                                        "Mati, langsung bunyi di volume penuh"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.isFadeInEnabled,
                                onCheckedChange = viewModel::updateFadeInEnabled
                            )
                        }
                        if (uiState.isFadeInEnabled) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(10, 20, 30, 60).forEach { secs ->
                                    FilterChip(
                                        selected = uiState.fadeInDurationSeconds == secs,
                                        onClick = { viewModel.updateFadeInDuration(secs) },
                                        label = { Text("$secs dtk") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Nada Dering Lokal & Getar
            EditorSectionCard(title = "Nada Dering Lokal & Getar") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nada Terpilih",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = ringtoneTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (isPreviewPlaying) {
                                    previewPlayer.stop()
                                    isPreviewPlaying = false
                                } else {
                                    isPreviewPlaying = true
                                    previewPlayer.playPreview(uiState.ringtoneUri) {
                                        isPreviewPlaying = false
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPreviewPlaying) "Hentikan pratinjau" else "Putar pratinjau"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                previewPlayer.stop()
                                isPreviewPlaying = false
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    uiState.ringtoneUri?.let {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                    }
                                }
                                systemRingtoneLauncher.launch(intent)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text("Nada Sistem")
                        }
                        OutlinedButton(
                            onClick = {
                                previewPlayer.stop()
                                isPreviewPlaying = false
                                localAudioLauncher.launch(arrayOf("audio/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text("File Lokal")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Aktifkan Getar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Switch(
                            checked = uiState.vibrateEnabled,
                            onCheckedChange = viewModel::updateVibrateEnabled
                        )
                    }
                }
            }

            Button(
                onClick = {
                    previewPlayer.stop()
                    viewModel.saveAlarm(onSaved = onNavigateBack)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (uiState.isEditMode) "Simpan Perubahan" else "Simpan & Aktifkan Alarm",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

        if (showTestChallengeModal) {
            TestChallengeModal(
                difficulty = uiState.difficulty,
                questionCount = uiState.questionCount,
                generator = viewModel.mathQuestionGenerator,
                onDismiss = { showTestChallengeModal = false }
            )
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
