package com.uppergrades.videoprodpro.ui.billing

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.BuildConfig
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
                Column {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Quota status pill
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = billingState.entitlement.quota.badgeSummary(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Key Pro benefits
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Studio Polish exports: burned-in captions + .SRT, color match, skin tone, audio polish, music & intros/outros",
                "Turn rough notes into multi-shot scripts timed to your speaking pace",
                "Auto-Direct framing, zoom cues, Script Voices & 1-tap scene rewrites",
                "Organize unlimited Projects with per-brand intros, outros, music & voices",
                "Sync scripts from your Google Drive VideoCrew folder & project subfolders",
                "200 managed Cloud AI scripts per month — zero API key setup",
            ).forEach { benefit ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = benefit,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Text(
                text = "Filming, teleprompter, shot trimming, and clean unwatermarked exports always stay free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        // Plan cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            subscriptionOffers.forEach { offer ->
                val isSelected = offer.productId == selectedOffer.productId
                Surface(
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        },
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectProductId(offer.productId) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = offer.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                offer.badge?.let { badge ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            offer.trialDescription?.let { trial ->
                                Text(
                                    text = trial,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = offer.formattedPrice,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = offer.billingPeriodLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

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
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            if (billingState.isPurchasing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(8.dp))
                Text("Connecting to Google Play…")
            } else {
                val ctaLabel = if (selectedOffer.trialDescription != null) {
                    "Start 7-Day Free Trial · ${selectedOffer.formattedPrice}"
                } else {
                    "Continue · ${selectedOffer.formattedPrice}"
                }
                Text(ctaLabel, fontWeight = FontWeight.SemiBold)
            }
        }

        TextButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Not now",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val renewalDisclosure = if (selectedOffer.trialDescription != null) {
            "After your ${selectedOffer.trialDescription.lowercase()}, your subscription renews automatically at " +
                "${selectedOffer.formattedPrice} (${selectedOffer.billingPeriodLabel}) unless canceled at least 24 hours " +
                "before the end of the current period. Manage or cancel anytime in Google Play Subscriptions. " +
                "All video and audio processing stays private on your phone."
        } else {
            "Subscription renews automatically at ${selectedOffer.formattedPrice} (${selectedOffer.billingPeriodLabel}) " +
                "unless canceled at least 24 hours before the end of the current period. Manage or cancel anytime " +
                "in Google Play Subscriptions. All video and audio processing stays private on your phone."
        }
        Text(
            text = renewalDisclosure,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val linkContext = LocalContext.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onRestorePurchases) {
                Text("Restore Purchases")
            }
            if (onUseOwnApiKey != null) {
                TextButton(onClick = onUseOwnApiKey) {
                    Text("Use Own API Key")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    runCatching {
                        linkContext.startActivity(
                            Intent(Intent.ACTION_VIEW, BuildConfig.PRIVACY_POLICY_URL.toUri()),
                        )
                    }
                },
            ) {
                Text("Privacy Policy", style = MaterialTheme.typography.labelSmall)
            }
            Text(
                text = "·",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    runCatching {
                        linkContext.startActivity(
                            Intent(Intent.ACTION_VIEW, BuildConfig.TERMS_OF_SERVICE_URL.toUri()),
                        )
                    }
                },
            ) {
                Text("Terms of Service", style = MaterialTheme.typography.labelSmall)
            }
        }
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
