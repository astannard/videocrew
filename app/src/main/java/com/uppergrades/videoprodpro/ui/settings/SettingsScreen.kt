package com.uppergrades.videoprodpro.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.NanoDownloadState
import com.uppergrades.videoprodpro.domain.NanoModelAvailability
import com.uppergrades.videoprodpro.ui.theme.VideoProdProTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val nanoAvailability by viewModel.nanoAvailability.collectAsStateWithLifecycle()
    val nanoDownloadState by viewModel.nanoDownloadState.collectAsStateWithLifecycle()

    SettingsScreenContent(
        settings = settings,
        nanoAvailability = nanoAvailability,
        nanoDownloadState = nanoDownloadState,
        onBack = onBack,
        onTargetWpmChange = viewModel::updateTargetWordsPerMinute,
        onTargetSecondsPerCutChange = viewModel::updateTargetSecondsPerCut,
        onSyncScrollToWpmChange = viewModel::updateSyncScrollToWpm,
        onAutoStopOnSilenceChange = viewModel::updateAutoStopOnSilence,
        onSilenceStopSecondsChange = viewModel::updateSilenceStopSeconds,
        onCountdownChange = viewModel::updateCountdownSeconds,
        onDirectionDurationChange = viewModel::updateDirectionDisplaySeconds,
        onFontSizeChange = viewModel::updateFontSize,
        onOverlayOpacityChange = viewModel::updateOverlayOpacity,
        onMirrorChange = viewModel::updateMirrorFrontRecording,
        onAiEngineModeChange = viewModel::updateAiEngineMode,
        onGeminiApiKeyChange = viewModel::updateGeminiApiKey,
        onGeminiModelNameChange = viewModel::updateGeminiModelName,
        onRefreshNanoStatus = viewModel::refreshNanoStatus,
        onDownloadNanoModel = viewModel::downloadNanoModel,
        onResetDefaults = viewModel::resetToDefaults,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreenContent(
    settings: TeleprompterSettings,
    nanoAvailability: NanoModelAvailability = NanoModelAvailability.UNKNOWN,
    nanoDownloadState: NanoDownloadState = NanoDownloadState.Idle,
    onBack: () -> Unit,
    onTargetWpmChange: (Int) -> Unit,
    onTargetSecondsPerCutChange: (Float) -> Unit,
    onSyncScrollToWpmChange: (Boolean) -> Unit,
    onAutoStopOnSilenceChange: (Boolean) -> Unit,
    onSilenceStopSecondsChange: (Float) -> Unit,
    onCountdownChange: (Int) -> Unit,
    onDirectionDurationChange: (Float) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onOverlayOpacityChange: (Float) -> Unit,
    onMirrorChange: (Boolean) -> Unit,
    onAiEngineModeChange: (String) -> Unit = {},
    onGeminiApiKeyChange: (String) -> Unit = {},
    onGeminiModelNameChange: (String) -> Unit = {},
    onRefreshNanoStatus: () -> Unit = {},
    onDownloadNanoModel: () -> Unit = {},
    onResetDefaults: () -> Unit,
) {
    var wpmText by remember { mutableStateOf(settings.targetWordsPerMinute.toString()) }
    var cutSecText by remember {
        mutableStateOf(String.format(Locale.US, "%.1f", settings.targetSecondsPerCut))
    }

    LaunchedEffect(settings.targetWordsPerMinute) {
        if (wpmText.toIntOrNull() != settings.targetWordsPerMinute) {
            wpmText = settings.targetWordsPerMinute.toString()
        }
    }

    LaunchedEffect(settings.targetSecondsPerCut) {
        val parsed = cutSecText.toFloatOrNull()
        if (parsed == null || abs(parsed - settings.targetSecondsPerCut) >= 0.05f) {
            cutSecText = String.format(Locale.US, "%.1f", settings.targetSecondsPerCut)
        }
    }

    val wordsPerCut = settings.targetWordsPerCut
    val cutsPerMinute = 60f / settings.targetSecondsPerCut.coerceAtLeast(0.1f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onResetDefaults) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Section 1: Pacing & Cut Targets
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Pacing & Cut Targets",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // Target Words Per Minute
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Target Words Per Minute",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Speaking cadence used for script timing & pacing",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            OutlinedTextField(
                                value = wpmText,
                                onValueChange = { input ->
                                    val filtered = input.filter { it.isDigit() }.take(3)
                                    wpmText = filtered
                                    val parsed = filtered.toIntOrNull()
                                    if (parsed != null &&
                                        parsed in TeleprompterSettings.MIN_TARGET_WPM..TeleprompterSettings.MAX_TARGET_WPM
                                    ) {
                                        onTargetWpmChange(parsed)
                                    }
                                },
                                singleLine = true,
                                suffix = { Text("wpm", style = MaterialTheme.typography.labelSmall) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(112.dp),
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                110 to "Slow (110)",
                                140 to "Natural (140)",
                                165 to "Fast (165)",
                                190 to "Rapid (190)",
                            ).forEach { (preset, label) ->
                                FilterChip(
                                    selected = settings.targetWordsPerMinute == preset,
                                    onClick = { onTargetWpmChange(preset) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        Slider(
                            value = settings.targetWordsPerMinute.toFloat(),
                            onValueChange = { value ->
                                val stepped = ((value / 5f).roundToInt() * 5)
                                    .coerceIn(
                                        TeleprompterSettings.MIN_TARGET_WPM,
                                        TeleprompterSettings.MAX_TARGET_WPM,
                                    )
                                onTargetWpmChange(stepped)
                            },
                            valueRange = TeleprompterSettings.MIN_TARGET_WPM.toFloat()..
                                TeleprompterSettings.MAX_TARGET_WPM.toFloat(),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Target Seconds Per Cut
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCut,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Target Seconds Per Cut",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = "Average shot length between angle changes or B-roll cuts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            OutlinedTextField(
                                value = cutSecText,
                                onValueChange = { input ->
                                    val sanitized = buildString {
                                        var seenDot = false
                                        for (ch in input) {
                                            if (ch.isDigit()) {
                                                append(ch)
                                            } else if (ch == '.' && !seenDot) {
                                                seenDot = true
                                                append(ch)
                                            }
                                        }
                                    }.take(4)
                                    cutSecText = sanitized
                                    val parsed = sanitized.toFloatOrNull()
                                    if (parsed != null &&
                                        parsed in TeleprompterSettings.MIN_TARGET_SECONDS_PER_CUT..
                                        TeleprompterSettings.MAX_TARGET_SECONDS_PER_CUT
                                    ) {
                                        onTargetSecondsPerCutChange(parsed)
                                    }
                                },
                                singleLine = true,
                                suffix = { Text("sec", style = MaterialTheme.typography.labelSmall) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(112.dp),
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                2.0f to "2.0s Shorts",
                                3.5f to "3.5s Punchy",
                                5.0f to "5.0s Standard",
                                8.0f to "8.0s Calm",
                            ).forEach { (preset, label) ->
                                FilterChip(
                                    selected = abs(settings.targetSecondsPerCut - preset) < 0.05f,
                                    onClick = { onTargetSecondsPerCutChange(preset) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        Slider(
                            value = settings.targetSecondsPerCut,
                            onValueChange = { value ->
                                val stepped = ((value * 2f).roundToInt() / 2f)
                                    .coerceIn(
                                        TeleprompterSettings.MIN_TARGET_SECONDS_PER_CUT,
                                        TeleprompterSettings.MAX_TARGET_SECONDS_PER_CUT,
                                    )
                                onTargetSecondsPerCutChange(stepped)
                            },
                            valueRange = TeleprompterSettings.MIN_TARGET_SECONDS_PER_CUT..
                                TeleprompterSettings.MAX_TARGET_SECONDS_PER_CUT,
                        )
                    }

                    // Derived pacing summary pill
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Derived Cut Pacing",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "~%.1f words per cut • %.1f cuts/min",
                                        wordsPerCut,
                                        cutsPerMinute,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Sync teleprompter scroll speed to Target WPM
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sync Teleprompter Speed to WPM",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Auto-paces script scrolling to match your Target WPM (override anytime with the speed slider)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.syncScrollToWpm,
                            onCheckedChange = onSyncScrollToWpmChange,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Smart Silence Auto-Stop
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart Auto-Stop on Silence",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Listens while filming and stops after silence around or after the expected clip end",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = settings.autoStopOnSilence,
                                onCheckedChange = onAutoStopOnSilenceChange,
                            )
                        }

                        if (settings.autoStopOnSilence) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Silence Before Auto-Stop",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1fs", settings.silenceStopSeconds),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Slider(
                                    value = settings.silenceStopSeconds,
                                    onValueChange = { value ->
                                        val stepped = ((value * 5f).roundToInt() / 5f).coerceIn(
                                            TeleprompterSettings.MIN_SILENCE_STOP_SECONDS,
                                            TeleprompterSettings.MAX_SILENCE_STOP_SECONDS,
                                        )
                                        onSilenceStopSecondsChange(stepped)
                                    },
                                    valueRange = TeleprompterSettings.MIN_SILENCE_STOP_SECONDS..
                                        TeleprompterSettings.MAX_SILENCE_STOP_SECONDS,
                                )
                            }
                        }
                    }
                }
            }

            // Section 2: Teleprompter Defaults
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Teleprompter Defaults",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Pre-Film Countdown", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (settings.countdownSeconds == 0) "Off" else "${settings.countdownSeconds}s",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 3, 5, 10).forEach { sec ->
                                FilterChip(
                                    selected = settings.countdownSeconds == sec,
                                    onClick = { onCountdownChange(sec) },
                                    label = { Text(if (sec == 0) "Off" else "${sec}s") },
                                )
                            }
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Direction Banner Duration", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = String.format(Locale.US, "%.1fs", settings.directionDisplaySeconds),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = settings.directionDisplaySeconds,
                            onValueChange = onDirectionDurationChange,
                            valueRange = 1.5f..6.0f,
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Script Text Size", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${settings.fontSizeSp.roundToInt()} sp",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = settings.fontSizeSp,
                            onValueChange = onFontSizeChange,
                            valueRange = 18f..52f,
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Script Backdrop Dimming", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${(settings.overlayOpacity * 100).roundToInt()}%",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = settings.overlayOpacity,
                            onValueChange = onOverlayOpacityChange,
                            valueRange = 0.15f..0.80f,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mirror Selfie Video", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Matches the mirrored front-camera preview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.mirrorFrontRecording,
                            onCheckedChange = onMirrorChange,
                        )
                    }
                }
            }

            // Section 3: AI Scripting Engine (Hybrid: Gemini Nano + Optional Cloud Gemini + Offline)
            var apiKeyDraft by remember { mutableStateOf(settings.geminiApiKey) }
            var showApiKey by remember { mutableStateOf(false) }

            LaunchedEffect(settings.geminiApiKey) {
                if (apiKeyDraft != settings.geminiApiKey) {
                    apiKeyDraft = settings.geminiApiKey
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "AI Scripting Engine",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Hybrid: Cloud Gemini, On-Device Gemini Nano, or Offline VPML Director",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Engine preference chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Preferred Engine",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                TeleprompterSettings.AI_ENGINE_AUTO to "Auto (Best)",
                                TeleprompterSettings.AI_ENGINE_ON_DEVICE to "On-Device Nano",
                                TeleprompterSettings.AI_ENGINE_CLOUD to "Cloud Gemini",
                                TeleprompterSettings.AI_ENGINE_OFFLINE to "Offline Director",
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = settings.aiEngineMode == mode,
                                    onClick = { onAiEngineModeChange(mode) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        if (settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_ON_DEVICE &&
                            nanoAvailability == NanoModelAvailability.UNAVAILABLE
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (settings.geminiApiKey.isNotBlank()) {
                                            "Gemini Nano isn’t supported on this device, so On-Device mode falls back to offline templates instead of using your Cloud API key."
                                        } else {
                                            "Gemini Nano isn’t supported on this device. Switch to Auto (Best) and add a Gemini API key for real AI scripts."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    FilledTonalButton(
                                        onClick = { onAiEngineModeChange(TeleprompterSettings.AI_ENGINE_AUTO) },
                                    ) {
                                        Text("Switch to Auto (Best)")
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // On-Device Gemini Nano status & download
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Gemini Nano (On-Device)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = nanoAvailability.displayLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (nanoAvailability == NanoModelAvailability.AVAILABLE) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                IconButton(onClick = onRefreshNanoStatus) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh Gemini Nano status",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            if (nanoAvailability == NanoModelAvailability.DOWNLOADABLE) {
                                FilledTonalButton(
                                    onClick = onDownloadNanoModel,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Download Gemini Nano Model")
                                }
                            }

                            when (val dl = nanoDownloadState) {
                                is NanoDownloadState.Downloading -> {
                                    if (dl.totalBytes > 0L) {
                                        LinearProgressIndicator(
                                            progress = { dl.progressFraction },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Text(
                                            text = "Downloading… ${(dl.progressFraction * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        Text(
                                            text = "Downloading Gemini Nano…",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                is NanoDownloadState.Error -> {
                                    Text(
                                        text = dl.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    // Optional Cloud Gemini API configuration
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Cloud Gemini API (Optional)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Add a Gemini API key for richer multi-shot scripts on any phone. Leave blank to stay 100% on-device / offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { value ->
                                apiKeyDraft = value
                                onGeminiApiKeyChange(value)
                            },
                            label = { Text("Gemini API Key") },
                            placeholder = { Text("AQ.… or AIza…") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                "gemini-flash-lite-latest" to "Flash-Lite (Fast)",
                                "gemini-3.5-flash" to "Gemini 3.5 Flash",
                                "gemini-pro-latest" to "Gemini Pro (Paid)",
                            ).forEach { (modelId, label) ->
                                FilterChip(
                                    selected = settings.geminiModelName == modelId,
                                    onClick = { onGeminiModelNameChange(modelId) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun SettingsScreenPreview() {
    VideoProdProTheme {
        SettingsScreenContent(
            settings = TeleprompterSettings(
                targetWordsPerMinute = 150,
                targetSecondsPerCut = 3.5f,
            ),
            onBack = {},
            onTargetWpmChange = {},
            onTargetSecondsPerCutChange = {},
            onSyncScrollToWpmChange = {},
            onAutoStopOnSilenceChange = {},
            onSilenceStopSecondsChange = {},
            onCountdownChange = {},
            onDirectionDurationChange = {},
            onFontSizeChange = {},
            onOverlayOpacityChange = {},
            onMirrorChange = {},
            onResetDefaults = {},
        )
    }
}
