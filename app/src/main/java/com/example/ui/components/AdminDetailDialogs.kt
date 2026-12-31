package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.admin.AdminUserEntry
import com.example.admin.RazorpayPaymentEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AdminDrillDownTarget {
    val title: String
    val subtitle: String

    data class UsersList(
        override val title: String,
        override val subtitle: String,
        val users: List<AdminUserEntry>,
        val emptyMessage: String = "No matching users in this category yet.",
    ) : AdminDrillDownTarget

    data class RazorpayPaymentsList(
        override val title: String,
        override val subtitle: String,
        val payments: List<RazorpayPaymentEntry>,
        val synced: Boolean,
        val syncError: String,
    ) : AdminDrillDownTarget
}

data class UnpauseRequest(
    val email: String,
    val displayName: String,
    val pausedRemainingDays: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDrillDownSheet(
    target: AdminDrillDownTarget,
    isMutating: Boolean,
    onManageUser: (String, String, Int?, String?) -> Unit,
    onRequestUnpause: (UnpauseRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("admin_drilldown_sheet"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = target.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("admin_drilldown_close"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close details")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            when (target) {
                is AdminDrillDownTarget.UsersList -> {
                    if (target.users.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 28.dp),
                        ) {
                            Text(
                                text = target.emptyMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(target.users, key = { it.email }) { user ->
                                DetailedAdminUserCard(
                                    user = user,
                                    isMutating = isMutating,
                                    onManageUser = onManageUser,
                                    onRequestUnpause = onRequestUnpause,
                                )
                            }
                        }
                    }
                }

                is AdminDrillDownTarget.RazorpayPaymentsList -> {
                    if (!target.synced) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = "Live Razorpay API sync unavailable: ${target.syncError.ifBlank { "Deploy latest payment-backend & check RAZORPAY_KEY_ID/SECRET" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }

                    if (target.payments.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 28.dp),
                        ) {
                            Text(
                                text = "No captured Razorpay payments returned yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(target.payments, key = { it.paymentId }) { payment ->
                                RazorpayPaymentDetailCard(
                                    payment = payment,
                                    onCall = { phone ->
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:+91$phone")),
                                            )
                                        }
                                    },
                                    onWhatsApp = { phone, name ->
                                        runCatching {
                                            val msg = "Namaste ${name.ifBlank { "ji" }}, main Prof. NEET team se baat kar raha hoon. Aapki payment (${payment.paymentId}) mil gayi hai — kya aapko app use karne me koi help chahiye?"
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$phone?text=${Uri.encode(msg)}")),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailedAdminUserCard(
    user: AdminUserEntry,
    isMutating: Boolean,
    onManageUser: (String, String, Int?, String?) -> Unit,
    onRequestUnpause: (UnpauseRequest) -> Unit,
) {
    val context = LocalContext.current
    val badgeColor = when (user.verificationLabel) {
        "RAZORPAY VERIFIED", "KV WEBHOOK VERIFIED" -> MaterialTheme.colorScheme.primary
        "MANUAL GRANT", "NOT ON RAZORPAY" -> MaterialTheme.colorScheme.error
        "REFUNDED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName.ifBlank { "Name not set yet" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (user.isAnonymousVisitor) "Visitor ID: ${user.email.removePrefix("visitor:")}" else "Email: ${user.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = badgeColor.copy(alpha = 0.14f)) {
                    Text(
                        text = user.verificationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            DetailMetaLine("Platform", "${user.platform} • App: ${user.appVersion.ifBlank { "—" }}")
            val liveLabel = user.liveStatusLabel.ifBlank {
                if (user.isOnline) "ONLINE NOW" else "OFFLINE"
            }
            DetailMetaLine(
                "Live Status",
                if (user.isOnline) "$liveLabel (active in last 5 min)"
                else "$liveLabel • Last seen ${formatDetailTime(user.lastSeenMs)}",
            )
            if (user.journeyStage.isNotBlank()) {
                DetailMetaLine("Journey Stage", user.journeyStage.replace('_', ' '))
            }
            if (user.activeAiModelLabel.isNotBlank() || user.activeAiModel.isNotBlank()) {
                DetailMetaLine(
                    "AI Model",
                    listOf(user.activeAiModelLabel, user.activeAiModel).filter { it.isNotBlank() }.distinct().joinToString(" • "),
                )
            }
            DetailMetaLine("Plan & Status", "${user.plan} (${if (user.blocked) "BLOCKED" else user.status})")
            if (user.blocked && user.blockReason.isNotBlank()) {
                DetailMetaLine("Block Reason", user.blockReason)
            }
            DetailMetaLine(
                "Paid Amount",
                when {
                    user.isVerifiedRazorpayPayment -> "₹${user.amountPaidInr} (Verified on Razorpay)"
                    user.isManualGrant -> "₹0 (Manual / Not matched on Razorpay)"
                    else -> "₹0 (Unpaid)"
                },
            )
            if (user.paymentId.isNotBlank()) {
                DetailMetaLine("Razorpay ID", user.paymentId)
            }
            if (user.originalPaymentSource.isNotBlank() || user.subSource.isNotBlank()) {
                DetailMetaLine("Grant / Hook", user.originalPaymentSource.ifBlank { user.subSource })
            }
            if (user.expiresAtMs > 0L) {
                DetailMetaLine("Expires", formatDetailTime(user.expiresAtMs))
            }
            if (user.firstSeenMs > 0L) {
                DetailMetaLine("First Seen", formatDetailTime(user.firstSeenMs))
            }
            DetailMetaLine("Last Seen", formatDetailTime(user.lastSeenMs))
            DetailMetaLine("Traffic Source", user.source)
            if (user.lastScreen.isNotBlank() || user.lastAction.isNotBlank()) {
                DetailMetaLine("Activity", listOf(user.lastScreen, user.lastAction).filter { it.isNotBlank() }.joinToString(" • "))
            }
            if (user.unpaidReason.isNotBlank()) {
                DetailMetaLine("Reason", user.unpaidReason)
            }

            if (user.city.isNotBlank()) {
                DetailMetaLine("City / Address", user.city)
            }
            if (user.contactEmail.isNotBlank()) {
                DetailMetaLine("Optional Email", user.contactEmail)
            }
            if (user.phone.isNotBlank()) {
                val safePhone = user.phone.filter { it.isDigit() }.takeLast(10)
                val greetingName = user.displayName.takeIf { it.isNotBlank() && !it.startsWith("Website Visitor", ignoreCase = true) } ?: "ji"
                val waMsg = "Namaste $greetingName, main Prof. NEET team se baat kar raha hoon. Kya aapko ₹10 trial ya app use karne me koi help chahiye?"
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:+91$safePhone")))
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Call +91 $safePhone", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$safePhone?text=${Uri.encode(waMsg)}")),
                                )
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(0.8f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WhatsApp", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            if (user.history.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
                Text(
                    text = "Step-by-Step Journey Trace (${user.history.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                user.history.forEach { step ->
                    val stepLine = buildList {
                        add(step.platform)
                        if (step.screen.isNotBlank()) add(step.screen)
                        if (step.action.isNotBlank()) add(step.action)
                        if (step.detail.isNotBlank()) add(step.detail)
                    }.joinToString(" • ")
                    Text(
                        text = "• ${formatDetailTime(step.tsMs)} — $stepLine",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!user.isAnonymousVisitor) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    if (user.status == "REVOKED") {
                        Button(
                            onClick = {
                                onRequestUnpause(
                                    UnpauseRequest(
                                        email = user.email,
                                        displayName = user.displayName,
                                        pausedRemainingDays = user.pausedRemainingDays,
                                    ),
                                )
                            },
                            enabled = !isMutating,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Unpause (Select Days)")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onManageUser(user.email, "grant_trial", 10, "trial") },
                            enabled = !isMutating,
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("+10d", style = MaterialTheme.typography.labelMedium) }
                        OutlinedButton(
                            onClick = { onManageUser(user.email, "grant_monthly", 31, "monthly") },
                            enabled = !isMutating,
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("+31d", style = MaterialTheme.typography.labelMedium) }
                        OutlinedButton(
                            onClick = { onManageUser(user.email, "revoke", null, null) },
                            enabled = !isMutating,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Pause", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RazorpayPaymentDetailCard(
    payment: RazorpayPaymentEntry,
    onCall: (String) -> Unit,
    onWhatsApp: (String, String) -> Unit,
) {
    val isRefunded = payment.isRefunded
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (isRefunded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (isRefunded) Icons.Rounded.WarningAmber else Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = if (isRefunded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = payment.paymentId,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (isRefunded) "REFUNDED" else "₹${payment.netAmountInr}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isRefunded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            DetailMetaLine("Plan & Method", "${payment.planLabel} • ${payment.method.ifBlank { "UPI/Online" }.uppercase(Locale.US)}")
            DetailMetaLine("Paid At", formatDetailTime(payment.createdAtMs))
            if (payment.email.isNotBlank()) DetailMetaLine("Razorpay Email", payment.email)
            if (payment.phone.isNotBlank()) DetailMetaLine("Razorpay Phone", "+91 ${payment.phone}")
            DetailMetaLine(
                "App Match",
                if (payment.matchedUserEmail.isNotBlank()) {
                    "Matched: ${payment.matchedUserName.ifBlank { payment.matchedUserEmail }}"
                } else {
                    "Paid on Razorpay — not linked to app user yet"
                },
            )
            if (payment.phone.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Button(
                        onClick = { onCall(payment.phone) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Call")
                    }
                    OutlinedButton(
                        onClick = { onWhatsApp(payment.phone, payment.matchedUserName) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnpauseUserDialog(
    request: UnpauseRequest,
    isMutating: Boolean,
    onConfirm: (days: Int, planType: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultDays = if (request.pausedRemainingDays > 0) request.pausedRemainingDays else 10
    var selectedDaysText by remember(request.email) { mutableStateOf(defaultDays.toString()) }
    var selectedPlanType by remember(request.email) { mutableStateOf("trial") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedDays = selectedDaysText.toIntOrNull()?.takeIf { it in 1..365 }
    val previewExpiry = parsedDays?.let {
        formatDetailTime(System.currentTimeMillis() + it * 24L * 60L * 60L * 1000L)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_unpause_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unpause & Set Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            request.displayName.ifBlank { request.email },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Text("Quick duration:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (request.pausedRemainingDays > 0) {
                        FilterChip(
                            selected = selectedDaysText == request.pausedRemainingDays.toString(),
                            onClick = {
                                selectedDaysText = request.pausedRemainingDays.toString()
                                selectedPlanType = "keep"
                                errorText = null
                            },
                            label = { Text("Remaining (${request.pausedRemainingDays}d)") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                    FilterChip(
                        selected = selectedDaysText == "10" && selectedPlanType == "trial",
                        onClick = {
                            selectedDaysText = "10"
                            selectedPlanType = "trial"
                            errorText = null
                        },
                        label = { Text("10d Trial") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = selectedDaysText == "30" && selectedPlanType == "monthly",
                        onClick = {
                            selectedDaysText = "30"
                            selectedPlanType = "monthly"
                            errorText = null
                        },
                        label = { Text("30d Monthly") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = selectedDaysText == "31" && selectedPlanType == "monthly",
                        onClick = {
                            selectedDaysText = "31"
                            selectedPlanType = "monthly"
                            errorText = null
                        },
                        label = { Text("31d Monthly") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }

                OutlinedTextField(
                    value = selectedDaysText,
                    onValueChange = { raw ->
                        selectedDaysText = raw.filter { it.isDigit() }.take(3)
                        errorText = null
                    },
                    label = { Text("Custom days to run after unpause (1–365)") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_unpause_days_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedPlanType == "trial",
                        onClick = { selectedPlanType = "trial" },
                        label = { Text("₹10 Trial Plan") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = selectedPlanType == "monthly",
                        onClick = { selectedPlanType = "monthly" },
                        label = { Text("₹100 Monthly Plan") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    )
                }

                if (previewExpiry != null) {
                    Text(
                        text = "Active from today for $parsedDays day(s) • Expires: $previewExpiry",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            val d = selectedDaysText.toIntOrNull()
                            if (d == null || d !in 1..365) {
                                errorText = "Enter between 1 and 365 days."
                            } else {
                                onConfirm(d, selectedPlanType)
                            }
                        },
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_unpause_confirm_button"),
                    ) { Text("Unpause Now") }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(102.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatDetailTime(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(epochMs))
}
