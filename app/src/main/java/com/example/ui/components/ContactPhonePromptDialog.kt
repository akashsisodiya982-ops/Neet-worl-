package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.TeachingLanguage

private val IndianMobileRegex = Regex("^[6-9]\\d{9}$")

@Composable
fun ContactPhonePromptDialog(
    activeLanguage: TeachingLanguage,
    initialPhone: String = "",
    initialCity: String = "",
    initialName: String = "",
    mandatory: Boolean = true,
    requirePhoneOtp: Boolean = false,
    isPhoneVerified: Boolean = false,
    otpSending: Boolean = false,
    otpVerifying: Boolean = false,
    otpCodeSent: Boolean = false,
    otpInfoMessage: String? = null,
    otpErrorMessage: String? = null,
    onSendOtp: ((phoneDigits: String, forceResend: Boolean) -> Unit)? = null,
    onVerifyOtp: ((otpCode: String) -> Unit)? = null,
    onSubmit: (phoneDigits: String, city: String, name: String) -> Unit,
    onSkip: (() -> Unit)? = null,
) {
    val isHindi = activeLanguage == TeachingLanguage.HINDI
    var phoneInput by remember(initialPhone) { mutableStateOf(initialPhone.filter { it.isDigit() }.take(10)) }
    var cityInput by remember(initialCity) { mutableStateOf(initialCity) }
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var otpInput by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var cityError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = {
            if (!mandatory) onSkip?.invoke()
        },
        properties = DialogProperties(
            dismissOnBackPress = !mandatory,
            dismissOnClickOutside = !mandatory,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_phone_prompt_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = when {
                            mandatory && isHindi -> "आगे बढ़ने के लिए ज़रूरी जानकारी"
                            mandatory -> "Required Student Details"
                            isHindi -> "मोबाइल और शहर अपडेट करें"
                            else -> "Update Phone & City"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!mandatory && onSkip != null) {
                        IconButton(
                            onClick = onSkip,
                            modifier = Modifier.testTag("contact_phone_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }
                }

                Text(
                    text = if (mandatory) {
                        if (isHindi) {
                            "Prof. NEET का उपयोग शुरू करने या जारी रखने के लिए अपना सही 10 अंकों का मोबाइल नंबर और शहर / पता भरना अनिवार्य है।"
                        } else {
                            "Please enter your valid 10-digit mobile number and City / Address to continue using Prof. NEET. This step is required."
                        }
                    } else {
                        if (isHindi) {
                            "अपना WhatsApp / मोबाइल नंबर और शहर / पता अपडेट करें ताकि हमारी टीम आपकी बेहतर मदद कर सके।"
                        } else {
                            "Update your WhatsApp / mobile number and City / Address so our mentor team can assist you better."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it.take(60)
                        nameError = null
                    },
                    label = { Text(if (isHindi) "आपका पूरा नाम *" else "Your Full Name *") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_name_input"),
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { raw ->
                        phoneInput = raw.filter { it.isDigit() }.take(10)
                        phoneError = null
                    },
                    label = {
                        Text(if (isHindi) "मोबाइल / WhatsApp नंबर *" else "10-digit Mobile / WhatsApp *")
                    },
                    prefix = {
                        Text(
                            text = "+91 ",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    placeholder = { Text("9876543210") },
                    singleLine = true,
                    isError = phoneError != null,
                    supportingText = phoneError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_phone_input"),
                )

                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { raw ->
                        cityInput = raw.take(120)
                        cityError = null
                    },
                    label = {
                        Text(if (isHindi) "शहर / जिला / पूरा पता *" else "Full City / District / Address *")
                    },
                    leadingIcon = { Icon(Icons.Rounded.LocationCity, contentDescription = null) },
                    placeholder = { Text(if (isHindi) "जैसे: विज्ञान नगर, कोटा, राजस्थान" else "e.g. Vigyan Nagar, Kota, Rajasthan") },
                    singleLine = true,
                    isError = cityError != null,
                    supportingText = cityError?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_city_input"),
                )

                if (onSendOtp != null && onVerifyOtp != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPhoneVerified) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isPhoneVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (isPhoneVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = when {
                                        isPhoneVerified && isHindi -> "मोबाइल OTP सत्यापित ✓"
                                        isPhoneVerified -> "Mobile OTP Verified ✓"
                                        requirePhoneOtp && isHindi -> "मोबाइल SMS OTP सत्यापन (अनिवार्य *)"
                                        requirePhoneOtp -> "Mobile SMS OTP Verification (Required *)"
                                        isHindi -> "मोबाइल SMS OTP सत्यापन (वैकल्पिक)"
                                        else -> "Mobile SMS OTP Verification (Optional)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPhoneVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            if (!isPhoneVerified) {
                                OutlinedButton(
                                    onClick = {
                                        if (!IndianMobileRegex.matches(phoneInput)) {
                                            phoneError = if (isHindi) {
                                                "पहले सही 10 अंकों का मोबाइल नंबर लिखें।"
                                            } else {
                                                "Enter a valid 10-digit Indian mobile number first."
                                            }
                                        } else {
                                            onSendOtp(phoneInput, otpCodeSent)
                                        }
                                    },
                                    enabled = !otpSending && !otpVerifying,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("contact_send_otp_button"),
                                ) {
                                    Text(
                                        when {
                                            otpSending -> if (isHindi) "OTP भेजा जा रहा है..." else "Sending OTP..."
                                            otpCodeSent -> if (isHindi) "OTP दोबारा भेजें" else "Resend SMS OTP"
                                            else -> if (isHindi) "SMS OTP भेजें" else "Send SMS OTP"
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (otpCodeSent) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        OutlinedTextField(
                                            value = otpInput,
                                            onValueChange = { otpInput = it.filter { ch -> ch.isDigit() }.take(6) },
                                            label = { Text(if (isHindi) "6 अंकों का OTP" else "6-digit OTP") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("contact_otp_input"),
                                        )
                                        Button(
                                            onClick = { onVerifyOtp(otpInput) },
                                            enabled = !otpVerifying && otpInput.length == 6,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("contact_verify_otp_button"),
                                        ) {
                                            Text(if (otpVerifying) "..." else if (isHindi) "जांचें" else "Verify")
                                        }
                                    }
                                }
                            }

                            if (!otpInfoMessage.isNullOrBlank()) {
                                Text(
                                    text = otpInfoMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (!otpErrorMessage.isNullOrBlank()) {
                                Text(
                                    text = otpErrorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!mandatory && onSkip != null) {
                        OutlinedButton(
                            onClick = onSkip,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("contact_phone_skip_button"),
                        ) {
                            Text(if (isHindi) "बंद करें" else "Cancel")
                        }
                    }
                    val otpBlocked = requirePhoneOtp && !isPhoneVerified
                    Button(
                        onClick = {
                            val cleanName = nameInput.trim()
                            val cleanCity = cityInput.trim()
                            var valid = true
                            if (cleanName.length < 2) {
                                nameError = if (isHindi) {
                                    "कृपया अपना पूरा नाम लिखें।"
                                } else {
                                    "Please enter your full name."
                                }
                                valid = false
                            }
                            if (!IndianMobileRegex.matches(phoneInput)) {
                                phoneError = if (isHindi) {
                                    "कृपया सही 10 अंकों का मोबाइल नंबर लिखें।"
                                } else {
                                    "Enter a valid 10-digit Indian mobile number."
                                }
                                valid = false
                            }
                            if (cleanCity.length < 5) {
                                cityError = if (isHindi) {
                                    "कृपया शहर / पूरा पता लिखें (कम से कम 5 अक्षर)।"
                                } else {
                                    "Please enter your full city or address (at least 5 characters)."
                                }
                                valid = false
                            }
                            if (valid && !otpBlocked) {
                                onSubmit(phoneInput, cleanCity, cleanName)
                            }
                        },
                        enabled = !otpBlocked,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(if (mandatory) 1f else 1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("contact_phone_submit_button"),
                    ) {
                        Text(
                            text = when {
                                mandatory && isHindi -> "सेव करके आगे बढ़ें"
                                mandatory -> "Save & Continue"
                                isHindi -> "अपडेट करें"
                                else -> "Save Changes"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (isHindi) {
                            "सुरक्षित — केवल Prof. NEET सपोर्ट द्वारा सहायता के लिए उपयोग होगा।"
                        } else {
                            "Private — used only by Prof. NEET support to assist you."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

