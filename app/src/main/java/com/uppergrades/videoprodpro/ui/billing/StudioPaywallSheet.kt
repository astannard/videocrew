package com.uppergrades.videoprodpro.ui.billing

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.billing.BillingCatalog
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioPaywallSheet(
    billingState: BillingUiState,
    headline: String = "Get VideoCrew Pro",
    subtitle: String = "Keep turning rough notes into directed multi-shot scripts — with a 7-day free trial.",
    onPurchaseOffer: (Activity, PlanOffer) -> Unit,
    onRestorePurchases: () -> Unit,
    onUseOwnApiKey: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    // The plans may have failed to load when the app started, so ask again now.
    LaunchedEffect(Unit) {
        (context.applicationContext as? VideoProdProApp)?.container?.playBillingManager?.reloadCatalogIfMissing()
    }
    val subscriptionOffers = remember(billingState.offers) {
        billingState.offers.filter { it.isSubscription }.ifEmpty { BillingCatalog.previewOffers() }
    }
    var selectedProductId by remember(subscriptionOffers) {
        mutableStateOf(
            subscriptionOffers.firstOrNull { it.isRecommended }?.productId
                ?: subscriptionOffers.first().productId,
        )
    }
    val selectedOffer = subscriptionOffers.firstOrNull { it.productId == selectedProductId }
        ?: subscriptionOffers.first()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        StudioPaywallContent(
            billingState = billingState,
            headline = headline,
            subtitle = subtitle,
            subscriptionOffers = subscriptionOffers,
            selectedOffer = selectedOffer,
            onSelectProductId = { selectedProductId = it },
            canLaunchPurchase = activity != null,
            onStartPurchase = { activity?.let { onPurchaseOffer(it, selectedOffer) } },
            onRestorePurchases = onRestorePurchases,
            onUseOwnApiKey = onUseOwnApiKey,
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun StudioPaywallContent(
    billingState: BillingUiState,
    headline: String = "Get VideoCrew Pro",
    subtitle: String = "Keep turning rough notes into directed multi-shot scripts — with a 7-day free trial.",
    subscriptionOffers: List<PlanOffer> = BillingCatalog.previewOffers(),
    selectedOffer: PlanOffer = subscriptionOffers.first(),
    onSelectProductId: (String) -> Unit = {},
    canLaunchPurchase: Boolean = true,
    onStartPurchase: () -> Unit = {},
    onRestorePurchases: () -> Unit = {},
    onUseOwnApiKey: (() -> Unit)? = null,
    onDismiss: () -> Unit = {},
) {
    val trialLabel = selectedOffer.trialDescription
    val linkContext = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        // Scrolls if it has to. The button below stays on screen whatever the phone size.
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Plans first, side by side, so both prices are visible straight away.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                subscriptionOffers.forEach { offer ->
                    PlanCard(
                        offer = offer,
                        isSelected = offer.productId == selectedOffer.productId,
                        onSelect = { onSelectProductId(offer.productId) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "200 AI scripts a month, timed to how you speak",
                    "AI edits, shot directions and your own script voices",
                    "3D opening titles that stand behind you",
                    "Captions, color match, clean audio, music, intros and outros",
                    "Projects with their own intros, music and voices",
                ).forEach { benefit ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(text = benefit, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Text(
                text = "Filming, the teleprompter, the watch remote, trimming and exports without a watermark stay free. " +
                    "Your video and audio are processed privately on your phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = billingState.entitlement.quota.badgeSummary(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PaywallLink("Restore purchases", onRestorePurchases)
                if (onUseOwnApiKey != null) {
                    PaywallLink("Use my own Gemini key", onUseOwnApiKey)
                }
                PaywallLink("Privacy Policy") {
                    runCatching {
                        linkContext.startActivity(
                            Intent(Intent.ACTION_VIEW, BuildConfig.PRIVACY_POLICY_URL.toUri()),
                        )
                    }
                }
                PaywallLink("Terms of Service") {
                    runCatching {
                        linkContext.startActivity(
                            Intent(Intent.ACTION_VIEW, BuildConfig.TERMS_OF_SERVICE_URL.toUri()),
                        )
                    }
                }
            }
        }

        // Pinned: messages, the subscribe button, and what it will cost.
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            billingState.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            billingState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = onStartPurchase,
                enabled = (!billingState.isPurchasing) && canLaunchPurchase,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (billingState.isPurchasing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Connecting to Google Play…", maxLines = 1)
                } else {
                    Text(
                        text = if (trialLabel != null) "Start ${trialLabel.lowercase()}" else "Subscribe",
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = buildString {
                    if (trialLabel != null) append("After your ${trialLabel.lowercase()}, it's ") else append("It's ")
                    append("${selectedOffer.formattedPrice} ${selectedOffer.billingPeriodLabel}. ")
                    append("Renews automatically unless you cancel in Google Play at least 24 hours before it's due.")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlanCard(
    offer: PlanOffer,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Surface(
        color = if (isSelected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = colors.onSurface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) colors.primary else colors.outline,
        ),
        shape = shape,
        modifier = modifier
            .clip(shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = offer.title, style = MaterialTheme.typography.titleSmall)
            Text(text = offer.formattedPrice, style = MaterialTheme.typography.titleLarge)
            Text(
                text = offer.billingPeriodLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            offer.badge?.let { badge ->
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                )
            }
        }
    }
}

@Composable
private fun PaywallLink(label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "Studio Paywall Sheet",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun StudioPaywallPreview() {
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            StudioPaywallContent(
                billingState = BillingUiState(),
                onUseOwnApiKey = {},
            )
        }
    }
}
