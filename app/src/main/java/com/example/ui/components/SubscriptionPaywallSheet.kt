package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.BillingManager
import com.example.billing.SubscriptionPhase
import com.example.billing.SubscriptionUiState

/**
 * Full-screen paid gate shown in Release website APKs right after Google Sign-In:
 * - SubscriptionPhase.TRIAL_OFFER -> ₹10 for 10 days all-access trial screen
 * - SubscriptionPhase.RENEWAL_DUE -> Automatically switches to ₹100 / month recharge screen after 10 days
 *
 * There is no free plan.
 */
@Composable
fun SubscriptionPaywallGate(
    state: SubscriptionUiState,
    onOpenCheckout: (Context) -> Unit,
    onVerifyPayment: (String) -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    verifiedPhoneLabel: String? = null,
    onChangePhoneSignOut: (() -> Unit)? = null,
    showSourcePrompt: Boolean = false,
    onSelectSource: ((String) -> Unit)? = null,
    onDismissSource: (() -> Unit)? = null,
    onOpenGuide: (() -> Unit)? = null,
    onSubmitUnpaidReason: ((String) -> Unit)? = null,
) {
    val isRenewal = state.phase == SubscriptionPhase.RENEWAL_DUE

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_prof_avatar_1797751750553),
                    contentDescription = stringResource(R.string.cd_prof_avatar),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isRenewal) "Continue with Prof. NEET" else stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = if (isRenewal) {
                            "Your 10-day trial is complete — recharge ₹100/month to continue"
                        } else {
                            "Signed in! Start your ₹10 / 10-day trial to unlock every feature"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                if (!verifiedPhoneLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = if (onChangePhoneSignOut != null) 4.dp else 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = verifiedPhoneLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            if (onChangePhoneSignOut != null) {
                                TextButton(
                                    onClick = onChangePhoneSignOut,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = "Switch Google account",
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Switch", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                if (showSourcePrompt && onSelectSource != null && onDismissSource != null) {
                    AcquisitionSourceCard(
                        onSelectSource = onSelectSource,
                        onDismiss = onDismissSource,
                    )
                }

                if (onOpenGuide != null) {
                    OutlinedButton(
                        onClick = onOpenGuide,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("paywall_open_guide_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Step-by-Step Guide (कैसे शुरू करें?)")
                    }
                }

                PaywallPlanContent(
                    state = state,
                    onOpenCheckout = onOpenCheckout,
                    onVerifyPayment = onVerifyPayment,
                    onSubmitUnpaidReason = onSubmitUnpaidReason,
                )

                TextButton(
                    onClick = onOpenPrivacy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("gate_privacy_policy_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_privacy_button))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionPaywallSheet(
    state: SubscriptionUiState,
    onOpenCheckout: (Context) -> Unit,
    onVerifyPayment: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmitUnpaidReason: ((String) -> Unit)? = null,
) {
    val isRenewal = state.phase == SubscriptionPhase.RENEWAL_DUE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp).size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRenewal) "Monthly Recharge" else "Prof. NEET Pro",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = when {
                            state.isSubscribed -> "${state.activePlanLabel} • ${state.daysRemaining} days left"
                            isRenewal -> "10-day trial completed • ₹100 / month"
                            else -> "₹10 for 10 days trial → ₹100 / month"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            PaywallPlanContent(
                state = state,
                onOpenCheckout = onOpenCheckout,
                onVerifyPayment = onVerifyPayment,
                onSubmitUnpaidReason = onSubmitUnpaidReason,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaywallPlanContent(
    state: SubscriptionUiState,
    onOpenCheckout: (Context) -> Unit,
    onVerifyPayment: (String) -> Unit,
    onSubmitUnpaidReason: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    var identifierInput by remember(state.savedIdentifier) { mutableStateOf(state.savedIdentifier) }
    var selectedUnpaidReason by remember { mutableStateOf("") }
    val isRenewal = state.phase == SubscriptionPhase.RENEWAL_DUE

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isRenewal) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            1.5.dp,
            if (isRenewal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isRenewal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    if (isRenewal) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = if (isRenewal) "10-DAY TRIAL COMPLETED" else "10-DAY ALL-ACCESS TRIAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRenewal) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = if (isRenewal) state.recurringPriceText else state.introPriceText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isRenewal) {
                    "Your 10-day trial is over. Recharge ${state.recurringPriceText} to keep all features unlocked — your notes, bookmarks, and drill history stay safe."
                } else {
                    "Full access to every feature for 10 days. Then ${state.recurringPriceText} after your trial ends. Pay securely via UPI, Card, or Net Banking."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProFeatureRow("Prof. NEET AI Mentor (English, Hinglish & Hindi)")
            ProFeatureRow("4-Part Photo & Text Doubt Solver + 10-sec tricks")
            ProFeatureRow("NCERT PDF Audio Reader + live translation & Q&A")
            ProFeatureRow("Unlimited Same-Topic Mixed MCQs, Mocks & PYQs")
            ProFeatureRow("Revision Toolkit, Audio Recap, Spaced Review & Vault")
        }
    }

    if (state.isSubscribed) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = state.statusMessage ?: "Prof. NEET Pro is active on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Payment karne se pehle dhyan dein:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    text = "Payment complete hone ke baad screen par aane wale box se Payment ID (pay_...) copy kar lein. Wapas app me aakar neeche verification box me Payment ID paste karein aur 'Verify Payment' par tap karein.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Button(
            onClick = { onOpenCheckout(context) },
            enabled = !state.isLoading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_subscription_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isRenewal) {
                    "Recharge — ${state.recurringPriceText}"
                } else {
                    "Start Trial — ${state.introPriceText}"
                },
                fontWeight = FontWeight.Bold,
            )
        }

        // Verification section after user completes payment on checkout page
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (isRenewal) "Already recharged? Verify payment" else "Already paid? Verify your trial",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = identifierInput,
                    onValueChange = { identifierInput = it },
                    label = { Text("Phone, Email, or Payment ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_identifier_input"),
                )
                OutlinedButton(
                    onClick = { onVerifyPayment(identifierInput) },
                    enabled = !state.isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("verify_payment_button"),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verifying...")
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Payment")
                    }
                }
            }
        }

        if (onSubmitUnpaidReason != null) {
            val reasons = remember {
                listOf(
                    "UPI/Card issue" to "UPI / Card issue",
                    "Price high" to "Price feels high",
                    "Want to try first" to "Want to try first",
                    "Payment confusion" to "Payment confusion",
                    "Just checking" to "Just checking",
                )
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Abhi pay nahi kar rahe? 1 tap mein reason batayein (optional):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        reasons.forEach { (code, label) ->
                            FilterChip(
                                selected = selectedUnpaidReason == code,
                                onClick = {
                                    selectedUnpaidReason = code
                                    onSubmitUnpaidReason(code)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    if (selectedUnpaidReason.isNotBlank()) {
                        Text(
                            text = "Thanks! Aapka feedback mil gaya. Help chahiye to neeche Support par message karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }

    if (!state.errorMessage.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
            )
        }
    } else if (!state.statusMessage.isNullOrBlank() && !state.isSubscribed) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = state.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BillingManager.WEBSITE_URL))
                runCatching { context.startActivity(intent) }
            },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Website")
        }
        OutlinedButton(
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BillingManager.SUPPORT_WHATSAPP_URL))
                runCatching { context.startActivity(intent) }
            },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Help / Support")
        }
    }

    Text(
        text = "App problem ka screenshot, payment issue, ya koi naya feature idea? ${BillingManager.SUPPORT_PHONE} (WhatsApp) par bhejein.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Direct secure checkout • UPI, Card & Net Banking • Support: ${BillingManager.SUPPORT_PHONE}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProFeatureRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
