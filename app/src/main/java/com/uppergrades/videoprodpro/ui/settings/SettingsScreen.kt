package com.uppergrades.videoprodpro.ui.settings

import android.app.Activity
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer
import com.uppergrades.videoprodpro.billing.ReviewCodeResult
import com.uppergrades.videoprodpro.billing.SubscriptionTier
import com.uppergrades.videoprodpro.data.BuiltInScriptVoices
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.data.VoicePacing
import com.uppergrades.videoprodpro.domain.NanoDownloadState
import com.uppergrades.videoprodpro.domain.NanoModelAvailability
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.components.StudioIndeterminateProgressBar
import com.uppergrades.videoprodpro.ui.components.StudioProgressBar
import com.uppergrades.videoprodpro.ui.components.StudioSlider
import com.uppergrades.videoprodpro.ui.theme.ProdProTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.focus.onFocusChanged
import com.uppergrades.videoprodpro.ui.components.DiscardChangesDialog

/** Taps on the version number that open the app-store review code box. */
private const val REVIEW_CODE_TAPS = 7

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    FILMING("Filming"),
    AI("AI & Voices"),
    CLOUD("Cloud"),
    PLAN("Plan"),
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val scriptVoices by viewModel.scriptVoices.collectAsStateWithLifecycle()
    val nanoAvailability by viewModel.nanoAvailability.collectAsStateWithLifecycle()
    val nanoDownloadState by viewModel.nanoDownloadState.collectAsStateWithLifecycle()

    SettingsScreenContent(
        settings = settings,
        billingState = billingState,
        scriptVoices = scriptVoices,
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
        onManagedAiEndpointUrlChange = viewModel::updateManagedAiEndpointUrl,
        onDefaultScriptVoiceChange = viewModel::updateDefaultScriptVoiceId,
        onSaveScriptVoice = viewModel::saveScriptVoice,
        onResetBuiltInVoice = viewModel::resetBuiltInScriptVoice,
        onDeleteCustomVoice = viewModel::deleteCustomScriptVoice,
        onPurchaseOffer = viewModel::launchPurchase,
        onRestorePurchases = viewModel::restorePurchases,
        onRedeemReviewCode = viewModel::redeemReviewCode,
        onClearBillingMessages = viewModel::clearBillingMessages,
        onLogPaywallShown = viewModel::logPaywallShown,
        onRefreshNanoStatus = viewModel::refreshNanoStatus,
        onDownloadNanoModel = viewModel::downloadNanoModel,
        onDebugProPreviewChange = viewModel::updateDebugProPreviewEnabled,
        onResetDefaults = viewModel::resetToDefaults,
    )
}

/** Lets an app-store reviewer open Pro with the code from the Play Console sign-in details. */
@Composable
private fun ReviewCodeDialog(
    onRedeem: (String, (ReviewCodeResult) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (granted) "Pro is on" else "App review access") },
        text = {
            if (granted) {
                Text("Every Pro feature is unlocked on this device for 30 days.")
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        problem = null
                    },
                    label = { Text("Review code") },
                    singleLine = true,
                    enabled = !checking,
                    isError = problem != null,
                    supportingText = problem?.let { message -> { Text(message) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            if (granted) {
                TextButton(onClick = onDismiss) { Text("Done") }
            } else {
                TextButton(
                    enabled = !checking && code.isNotBlank(),
                    onClick = {
                        checking = true
                        onRedeem(code) { result ->
                            checking = false
                            when (result) {
                                is ReviewCodeResult.Granted -> granted = true
                                ReviewCodeResult.WrongCode -> problem = "That code isn't right."
                                ReviewCodeResult.Unavailable ->
                                    problem = "Couldn't check the code. Check you're online and try again."
                            }
                        }
                    },
                ) {
                    Text(if (checking) "Checking…" else "Unlock")
                }
            }
        },
        dismissButton = {
            if (!granted) TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreenContent(
    settings: TeleprompterSettings,
    billingState: BillingUiState = BillingUiState(),
    scriptVoices: List<ScriptVoice> = BuiltInScriptVoices.all,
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
    onManagedAiEndpointUrlChange: (String) -> Unit = {},
    onDefaultScriptVoiceChange: (String) -> Unit = {},
    onSaveScriptVoice: (ScriptVoice, Boolean) -> Unit = { _, _ -> },
    onResetBuiltInVoice: (String) -> Unit = {},
    onDeleteCustomVoice: (String) -> Unit = {},
    onPurchaseOffer: (Activity, PlanOffer) -> Unit = { _, _ -> },
    onRestorePurchases: () -> Unit = {},
    onRedeemReviewCode: (String, (ReviewCodeResult) -> Unit) -> Unit = { _, _ -> },
    onClearBillingMessages: () -> Unit = {},
    onLogPaywallShown: (PaywallSource) -> Unit = {},
    onRefreshNanoStatus: () -> Unit = {},
    onDownloadNanoModel: () -> Unit = {},
    onDebugProPreviewChange: (Boolean) -> Unit = {},
    onResetDefaults: () -> Unit,
) {
    val context = LocalContext.current
    var showPaywallSheet by remember { mutableStateOf(false) }
    var editingVoice by remember { mutableStateOf<ScriptVoice?>(null) }
    var creatingNewVoice by remember { mutableStateOf(false) }
    val hasProAccess = ProTrialPolicy.canAccessAiScripting(billingState.entitlement, settings)
    var showConfirmReset by remember { mutableStateOf(false) }
    var versionTaps by remember { mutableIntStateOf(0) }
    var showReviewCode by remember { mutableStateOf(false) }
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
                    TextButton(onClick = { showConfirmReset = true }) {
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
        var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
        val scrollState = rememberScrollState()
        LaunchedEffect(selectedCategory) {
            scrollState.scrollTo(0)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(SettingsCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = {
                            Text(
                                text = category.label,
                                maxLines = 1,
                                fontWeight = if (selectedCategory == category) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                            )
                        },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            // Section 0: VideoProdPro Studio Subscription
            if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.PLAN) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                border = BorderStroke(
                    1.dp,
                    if (billingState.entitlement.hasStudioSubscription) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    },
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = "VideoCrew Pro",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = billingState.entitlement.quota.badgeSummary(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            color = if (billingState.entitlement.tier == SubscriptionTier.STUDIO) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = billingState.entitlement.tier.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (billingState.entitlement.tier == SubscriptionTier.STUDIO) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = if (billingState.entitlement.hasStudioSubscription) {
                            "AI scripts (200 a month), shot directions and script voices are all active."
                        } else {
                            "Turn rough notes into ready-to-film scripts, with shot directions and your own script voices (200 scripts a month, 7-day free trial). Filming, the teleprompter and exports without a watermark stay free."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    billingState.statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    billingState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!billingState.entitlement.hasStudioSubscription) {
                            Button(
                                onClick = {
                                    onClearBillingMessages()
                                    onLogPaywallShown(PaywallSource.SETTINGS)
                                    showPaywallSheet = true
                                },
                                modifier = Modifier.weight(1.2f),
                            ) {
                                Text("Upgrade to Pro")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            "https://play.google.com/store/account/subscriptions".toUri(),
                                        )
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.weight(1.2f),
                            ) {
                                Text("Manage Plan")
                            }
                        }
                        OutlinedButton(
                            onClick = onRestorePurchases,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Restore")
                        }
                    }
                }
            }
            }

            // Section 1: Pacing & Cut Targets
            if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.FILMING) {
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

                        StudioSlider(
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

                        StudioSlider(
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
                                text = "Scroll at my speaking pace",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Matches the teleprompter to your words per minute. You can still change it with the speed slider.",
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
                                StudioSlider(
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
            }

            // Section 2: Teleprompter Defaults
            if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.FILMING) {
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
                        StudioSlider(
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
                        StudioSlider(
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
                        StudioSlider(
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
            }

            // Section 2.5: Script Voices
            if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.AI) {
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = "Script Voices",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "One consistent voice per scene — adapt presets or add your own",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (!hasProAccess) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Pro",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        scriptVoices.forEach { voice ->
                            val isDefault = settings.defaultScriptVoiceId == voice.id
                            Surface(
                                color = if (isDefault) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isDefault) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    },
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (hasProAccess) {
                                            editingVoice = voice
                                        } else {
                                            onClearBillingMessages()
                                            onLogPaywallShown(PaywallSource.LOCKED_BUTTON)
                                            showPaywallSheet = true
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = voice.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            if (isDefault) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(999.dp),
                                                ) {
                                                    Text(
                                                        text = "Default",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                            if (!voice.isBuiltIn || voice.isCustomized) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(999.dp),
                                                ) {
                                                    Text(
                                                        text = if (!voice.isBuiltIn) "Custom" else "Edited",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${voice.pacing.displayName} · ${voice.shortSummary}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!isDefault) {
                                        TextButton(
                                            onClick = {
                                                if (hasProAccess) {
                                                    onDefaultScriptVoiceChange(voice.id)
                                                } else {
                                                    onClearBillingMessages()
                                                    onLogPaywallShown(PaywallSource.LOCKED_BUTTON)
                                                    showPaywallSheet = true
                                                }
                                            },
                                        ) {
                                            Text("Use", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Default voice",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Icon(
                                        imageVector = if (hasProAccess) Icons.Default.Edit else Icons.Default.Lock,
                                        contentDescription = if (hasProAccess) "Edit voice" else "Pro feature",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (hasProAccess) {
                                creatingNewVoice = true
                            } else {
                                onClearBillingMessages()
                                onLogPaywallShown(PaywallSource.LOCKED_BUTTON)
                                showPaywallSheet = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = if (hasProAccess) Icons.Default.Add else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasProAccess) "New Custom Voice" else "Unlock Script Voices with VideoCrew Pro")
                    }
                }
            }
            }

            // Section 3: AI Scripting Engine (Hybrid: Managed Cloud AI + On-Device Nano + Optional BYOK)
            if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.AI) {
            var apiKeyDraft by remember { mutableStateOf(settings.geminiApiKey) }
            var endpointDraft by remember { mutableStateOf(settings.managedAiEndpointUrl) }
            var showApiKey by remember { mutableStateOf(false) }
            var showAdvancedByok by remember {
                mutableStateOf(
                    settings.geminiApiKey.isNotBlank() || settings.managedAiEndpointUrl.isNotBlank(),
                )
            }

            // Saved values only replace what's in a text box while nobody is typing in it. Otherwise a
            // slow save could undo the latest letters, or refill a box that was cleared on purpose.
            var isApiKeyFocused by remember { mutableStateOf(false) }
            var isEndpointFocused by remember { mutableStateOf(false) }
            LaunchedEffect(settings.geminiApiKey, isApiKeyFocused) {
                if (!isApiKeyFocused) {
                    apiKeyDraft = settings.geminiApiKey
                }
            }

            LaunchedEffect(settings.managedAiEndpointUrl, isEndpointFocused) {
                if (!isEndpointFocused) {
                    endpointDraft = settings.managedAiEndpointUrl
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
                                text = "AI for scripts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Choose where your scripts are written",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Engine preference chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Write scripts with",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                TeleprompterSettings.AI_ENGINE_AUTO to "Auto (Best)",
                                TeleprompterSettings.AI_ENGINE_MANAGED_CLOUD to "VideoCrew Cloud AI",
                                TeleprompterSettings.AI_ENGINE_ON_DEVICE to "AI on this phone",
                                TeleprompterSettings.AI_ENGINE_CLOUD to "My own Gemini key",
                                TeleprompterSettings.AI_ENGINE_OFFLINE to "Templates (no AI)",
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
                                            "This phone can’t run AI by itself, so you’ll get basic templates instead of AI scripts."
                                        } else {
                                            "This phone can’t run AI by itself, so you’ll get basic templates. Switch to Auto (Best) to use VideoCrew Cloud AI."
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
                                        text = "AI on this phone (Gemini Nano)",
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
                                        contentDescription = "Check again",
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
                                    Text("Download AI to this phone")
                                }
                            }

                            when (val dl = nanoDownloadState) {
                                is NanoDownloadState.Downloading -> {
                                    if (dl.totalBytes > 0L) {
                                        StudioProgressBar(
                                            progress = { dl.progressFraction },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Text(
                                            text = "Downloading… ${(dl.progressFraction * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        StudioIndeterminateProgressBar(modifier = Modifier.fillMaxWidth())
                                        Text(
                                            text = "Downloading AI to this phone…",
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

                    // Collapsible Advanced BYOK & Custom Proxy section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAdvancedByok = !showAdvancedByok }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = "Advanced: use your own Gemini key",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (settings.geminiApiKey.isNotBlank()) {
                                            "Your key is saved"
                                        } else {
                                            "Optional. Most people don't need this."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showAdvancedByok) {
                                    Icons.Default.ExpandLess
                                } else {
                                    Icons.Default.ExpandMore
                                },
                                contentDescription = if (showAdvancedByok) "Collapse" else "Expand",
                            )
                        }

                        if (showAdvancedByok) {
                            Text(
                                text = "VideoCrew Pro works without this. If you have your own Gemini key from Google AI Studio, add it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { value ->
                                    apiKeyDraft = value
                                    onGeminiApiKeyChange(value)
                                },
                                label = { Text("Gemini key") },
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isApiKeyFocused = it.isFocused },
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

                            OutlinedTextField(
                                value = endpointDraft,
                                onValueChange = { value ->
                                    endpointDraft = value
                                    onManagedAiEndpointUrlChange(value)
                                },
                                label = { Text("Custom AI server address (optional)") },
                                placeholder = { Text("https://…-generateScript.a.run.app") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isEndpointFocused = it.isFocused },
                            )
                        }
                    }
                }
            }
            }

            // Section 3.5: Test builds only
            if (BuildConfig.ALLOW_PRO_PREVIEW &&
                (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.CLOUD)
            ) {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Debug: Simulate Pro Unlock",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Test builds only — toggle to test Pro features without Play Billing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.debugProPreviewEnabled,
                            onCheckedChange = onDebugProPreviewChange,
                        )
                    }
                    var showGimbalTest by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { showGimbalTest = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Gimbal test (experimental)") }
                    if (showGimbalTest) {
                        com.uppergrades.videoprodpro.ui.gimbal.GimbalTestScreen(onClose = { showGimbalTest = false })
                    }
                }
            }
            }

            // Section 4: About & Legal
            if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.PLAN) {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "About & Legal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "VideoCrew v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                versionTaps++
                                if (versionTaps >= REVIEW_CODE_TAPS) {
                                    versionTaps = 0
                                    showReviewCode = true
                                }
                            }
                            .padding(vertical = 12.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, BuildConfig.PRIVACY_POLICY_URL.toUri()),
                                    )
                                }
                            },
                        ) {
                            Text("Privacy Policy")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, BuildConfig.TERMS_OF_SERVICE_URL.toUri()),
                                    )
                                }
                            },
                        ) {
                            Text("Terms of Service")
                        }
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            "https://play.google.com/store/account/subscriptions?package=${BuildConfig.APPLICATION_ID}".toUri(),
                                        ),
                                    )
                                }
                            },
                        ) {
                            Text("Manage Subscriptions")
                        }
                    }
                }
            }
            }

            Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (editingVoice != null || creatingNewVoice) {
        val targetVoice = editingVoice
        ScriptVoiceEditorDialog(
            initialVoice = targetVoice,
            isDefault = targetVoice?.id == settings.defaultScriptVoiceId,
            onSave = { updated, setAsDefault ->
                onSaveScriptVoice(updated, setAsDefault)
                editingVoice = null
                creatingNewVoice = false
            },
            onResetBuiltIn = targetVoice?.takeIf { it.isBuiltIn && it.isCustomized }?.let { v ->
                {
                    onResetBuiltInVoice(v.id)
                    editingVoice = null
                }
            },
            onDeleteCustom = targetVoice?.takeIf { !it.isBuiltIn }?.let { v ->
                {
                    onDeleteCustomVoice(v.id)
                    editingVoice = null
                }
            },
            onDismiss = {
                editingVoice = null
                creatingNewVoice = false
            },
        )
    }

    if (showReviewCode) {
        ReviewCodeDialog(
            onRedeem = onRedeemReviewCode,
            onDismiss = { showReviewCode = false },
        )
    }

    if (showConfirmReset) {
        DiscardChangesDialog(
            title = "Reset all settings?",
            message = "Every setting goes back to how it started. This also " +
                "removes your own Gemini key if you added one. Your scenes and videos stay as they are.",
            discardLabel = "Reset",
            keepLabel = "Keep my settings",
            onDiscard = {
                showConfirmReset = false
                onResetDefaults()
            },
            onKeep = { showConfirmReset = false },
        )
    }

    if (showPaywallSheet) {
        StudioPaywallSheet(
            billingState = billingState,
            headline = "Unlock AI Scripting & Voices",
            subtitle = "Create multi-shot scripts, edit scenes, and customize Script Voices with VideoCrew Pro.",
            onPurchaseOffer = onPurchaseOffer,
            onRestorePurchases = onRestorePurchases,
            onUseOwnApiKey = { showPaywallSheet = false },
            onDismiss = { showPaywallSheet = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScriptVoiceEditorDialog(
    initialVoice: ScriptVoice?,
    isDefault: Boolean,
    onSave: (voice: ScriptVoice, setAsDefault: Boolean) -> Unit,
    onResetBuiltIn: (() -> Unit)? = null,
    onDeleteCustom: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var name by remember(initialVoice) { mutableStateOf(initialVoice?.name.orEmpty()) }
    var shortSummary by remember(initialVoice) { mutableStateOf(initialVoice?.shortSummary.orEmpty()) }
    var stylePrompt by remember(initialVoice) { mutableStateOf(initialVoice?.stylePrompt.orEmpty()) }
    var wordsToAvoid by remember(initialVoice) { mutableStateOf(initialVoice?.wordsToAvoid.orEmpty()) }
    var samplePhrase by remember(initialVoice) { mutableStateOf(initialVoice?.samplePhrase.orEmpty()) }
    var pacing by remember(initialVoice) {
        mutableStateOf(initialVoice?.pacing ?: VoicePacing.CONVERSATIONAL)
    }
    var setAsDefault by remember(initialVoice, isDefault) { mutableStateOf(isDefault) }
    var showConfirmDiscard by remember { mutableStateOf(false) }
    var showConfirmReset by remember { mutableStateOf(false) }
    var showConfirmDelete by remember { mutableStateOf(false) }

    val hasUnsavedChanges = name != initialVoice?.name.orEmpty() ||
        shortSummary != initialVoice?.shortSummary.orEmpty() ||
        stylePrompt != initialVoice?.stylePrompt.orEmpty() ||
        wordsToAvoid != initialVoice?.wordsToAvoid.orEmpty() ||
        samplePhrase != initialVoice?.samplePhrase.orEmpty() ||
        pacing != (initialVoice?.pacing ?: VoicePacing.CONVERSATIONAL) ||
        setAsDefault != isDefault

    fun requestClose() {
        if (hasUnsavedChanges) showConfirmDiscard = true else onDismiss()
    }

    AlertDialog(
        onDismissRequest = { requestClose() },
        title = {
            Text(
                text = if (initialVoice == null) "New Script Voice" else "Edit Script Voice",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Voice Name") },
                    placeholder = { Text("e.g. Executive Briefing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Pacing",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoicePacing.entries.forEach { option ->
                            FilterChip(
                                selected = pacing == option,
                                onClick = { pacing = option },
                                label = { Text(option.displayName) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = stylePrompt,
                    onValueChange = { stylePrompt = it.take(400) },
                    label = { Text("How this voice sounds") },
                    placeholder = {
                        Text("Describe tone, sentence length, attitude, and audience")
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = wordsToAvoid,
                    onValueChange = { wordsToAvoid = it.take(160) },
                    label = { Text("Words or habits to avoid (optional)") },
                    placeholder = { Text("e.g. slang, clickbait, corporate buzzwords") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = samplePhrase,
                    onValueChange = { samplePhrase = it.take(140) },
                    label = { Text("Sample opening line (optional)") },
                    placeholder = { Text("One line that captures your natural cadence") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shortSummary,
                    onValueChange = { shortSummary = it.take(90) },
                    label = { Text("Short label (optional)") },
                    placeholder = { Text("One-line summary shown in the voice list") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Use as default voice for new scripts",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = setAsDefault,
                        onCheckedChange = { setAsDefault = it },
                    )
                }
                if (onResetBuiltIn != null || onDeleteCustom != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        if (onResetBuiltIn != null) {
                            TextButton(onClick = { showConfirmReset = true }) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Reset to default")
                            }
                        }
                        if (onDeleteCustom != null) {
                            TextButton(onClick = { showConfirmDelete = true }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Delete voice", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val draft = ScriptVoice(
                        id = initialVoice?.id.orEmpty(),
                        name = name,
                        shortSummary = shortSummary,
                        stylePrompt = stylePrompt,
                        wordsToAvoid = wordsToAvoid,
                        samplePhrase = samplePhrase,
                        pacing = pacing,
                        mappedToneName = initialVoice?.mappedToneName,
                        isBuiltIn = initialVoice?.isBuiltIn == true,
                        isCustomized = initialVoice?.isCustomized == true,
                    )
                    onSave(draft, setAsDefault)
                },
                enabled = name.trim().isNotBlank() && stylePrompt.trim().isNotBlank(),
            ) {
                Text("Save Voice")
            }
        },
        dismissButton = {
            TextButton(onClick = { requestClose() }) {
                Text("Cancel")
            }
        },
    )

    if (showConfirmDiscard) {
        DiscardChangesDialog(
            title = "Discard your changes?",
            message = "What you've written for this voice hasn't been saved.",
            discardLabel = "Discard",
            keepLabel = "Keep editing",
            onDiscard = {
                showConfirmDiscard = false
                onDismiss()
            },
            onKeep = { showConfirmDiscard = false },
        )
    }

    if (showConfirmReset && onResetBuiltIn != null) {
        DiscardChangesDialog(
            title = "Reset this voice?",
            message = "Your changes to it will be replaced by the original.",
            discardLabel = "Reset",
            keepLabel = "Keep my version",
            onDiscard = {
                showConfirmReset = false
                onResetBuiltIn()
            },
            onKeep = { showConfirmReset = false },
        )
    }

    if (showConfirmDelete && onDeleteCustom != null) {
        DiscardChangesDialog(
            title = "Delete this voice?",
            message = "You can't undo this. Scripts you've already written stay as they are.",
            discardLabel = "Delete",
            keepLabel = "Keep it",
            onDiscard = {
                showConfirmDelete = false
                onDeleteCustom()
            },
            onKeep = { showConfirmDelete = false },
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun SettingsScreenPreview() {
    ProdProTheme {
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
