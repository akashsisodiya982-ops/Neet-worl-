package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.example.data.TeachingLanguage

data class TourStep(
    val titleEn: String,
    val titleHi: String,
    val hintEn: String,
    val hintHi: String,
    val tapTargetEn: String,
    val tapTargetHi: String,
)

object GuidedTourPrefs {
    private const val PREFS = "prof_neet_guided_tour_prefs"
    private const val KEY_PAYWALL_SEEN = "paywall_tour_seen_v1"
    private const val KEY_MAIN_SEEN = "main_tour_seen_v1"

    fun shouldShowPaywallTour(context: Context): Boolean =
        !context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PAYWALL_SEEN, false)

    fun markPaywallTourSeen(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_PAYWALL_SEEN, true) }
    }

    fun shouldShowMainTour(context: Context): Boolean =
        !context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_MAIN_SEEN, false)

    fun markMainTourSeen(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_MAIN_SEEN, true) }
    }

    fun resetAllTours(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_PAYWALL_SEEN, false)
                putBoolean(KEY_MAIN_SEEN, false)
            }
    }
}

val PaywallTourSteps = listOf(
    TourStep(
        titleEn = "Welcome! Choose Your Plan",
        titleHi = "स्वागत है! अपना प्लान देखें",
        hintEn = "Start with the ₹10 / 10-Day Trial to unlock every feature. After 10 days you can recharge ₹100/month.",
        hintHi = "₹10 / 10-दिन के ट्रायल से सारे फीचर्स खोलें। 10 दिन बाद ₹100/महीना से जारी रख सकते हैं।",
        tapTargetEn = "Check the highlighted plan card above",
        tapTargetHi = "ऊपर दिए गए प्लान कार्ड को देखें",
    ),
    TourStep(
        titleEn = "Tap Start Trial / Recharge",
        titleHi = "Start Trial बटन पर टैप करें",
        hintEn = "Use UPI, Card, or Net Banking safely. Enter the same Gmail you used to sign in here.",
        hintHi = "सुरक्षित रूप से UPI, कार्ड या नेट बैंकिंग से पेमेंट करें। वही Gmail डालें जिससे लॉगिन किया है।",
        tapTargetEn = "Tap 'Start Trial — ₹10' button",
        tapTargetHi = "'Start Trial — ₹10' बटन दबाएं",
    ),
    TourStep(
        titleEn = "Copy Your Payment ID (pay_...)",
        titleHi = "Payment ID (pay_...) कॉपी करें",
        hintEn = "Right after payment completes, copy the Payment ID shown on screen (and save a screenshot just in case).",
        hintHi = "पेमेंट पूरा होते ही स्क्रीन पर आने वाली pay_... ID कॉपी करें (और एक स्क्रीनशॉट भी रख लें)।",
        tapTargetEn = "Save your pay_... ID carefully",
        tapTargetHi = "pay_... ID ध्यान से कॉपी रखें",
    ),
    TourStep(
        titleEn = "Paste ID & Verify Payment",
        titleHi = "ID पेस्ट करके Verify दबाएं",
        hintEn = "Come back to this screen, paste your Email, Phone, or pay_... ID in the box and tap Verify Payment to unlock instantly!",
        hintHi = "वापस यहाँ आकर बॉक्स में Email, Phone या pay_... ID पेस्ट करें और 'Verify Payment' दबाएं — ऐप तुरंत खुल जाएगा!",
        tapTargetEn = "Tap 'Verify Payment' button",
        tapTargetHi = "'Verify Payment' पर टैप करें",
    ),
)

val MainAppTourSteps = listOf(
    TourStep(
        titleEn = "1. Home & Daily Mission",
        titleHi = "1. होम और आज का टारगेट",
        hintEn = "Your daily NEET mission, weak topics, and quick shortcuts live here. Switch English / Hinglish / Hindi anytime from the top button.",
        hintHi = "यहाँ आज का NEET टारगेट, कमजोर टॉपिक और शॉर्टकट मिलते हैं। ऊपर वाले बटन से कभी भी भाषा बदलें।",
        tapTargetEn = "Bottom Tab: Study",
        tapTargetHi = "नीचे टैब: Study",
    ),
    TourStep(
        titleEn = "2. NCERT Books & Audio Reader",
        titleHi = "2. NCERT किताबें और ऑडियो रीडर",
        hintEn = "Attach your NCERT PDF once and listen line-by-line with live translation and instant cross-questions.",
        hintHi = "अपनी NCERT PDF जोड़ें और लाइन-बाय-लाइन ऑडियो व्याख्या, अनुवाद और क्रॉस-क्वेश्चन के साथ पढ़ें।",
        tapTargetEn = "Bottom Tab: Books",
        tapTargetHi = "नीचे टैब: Books",
    ),
    TourStep(
        titleEn = "3. AI Mentor (Connect NCERT)",
        titleHi = "3. AI मेंटर (NCERT कनेक्ट करें)",
        hintEn = "Select Subject, Class & Chapter inside Mentor — it stays saved even when you go back so every answer matches your topic!",
        hintHi = "मेंटर में Subject, Class और Chapter चुनें — back करने पर भी सेव रहेगा ताकि हर जवाब आपके चैप्टर से मिले!",
        tapTargetEn = "Bottom Tab: Mentor",
        tapTargetHi = "नीचे टैब: Mentor",
    ),
    TourStep(
        titleEn = "4. MCQ Drill & Photo Doubt Solver",
        titleHi = "4. MCQ प्रैक्टिस और फोटो डाउट सॉल्वर",
        hintEn = "Practice PYQs, Assertion-Reason & timed mocks, or snap a question photo for a 4-part step-by-step solution.",
        hintHi = "PYQ, Assertion-Reason और टाइम्ड मॉक टेस्ट दें, या प्रश्न की फोटो भेजकर 4-पार्ट हल पाएं।",
        tapTargetEn = "Bottom Tab: Drill",
        tapTargetHi = "नीचे टैब: Drill",
    ),
    TourStep(
        titleEn = "5. 3D Virtual Lab & Notebook",
        titleHi = "5. 3D वर्चुअल लैब और नोटबुक",
        hintEn = "Open Interactive Virtual Lab from Home to explore 3D Biology, Chemistry & Physics models. Saved tricks & mistakes stay in Notes.",
        hintHi = "होम से Interactive Virtual Lab खोलकर 3D मॉडल देखें। आपके सेव किए नोट्स और गलतियाँ Notes टैब में मिलती हैं।",
        tapTargetEn = "Home → Virtual Lab • Bottom Tab: Notes",
        tapTargetHi = "होम → Virtual Lab • नीचे टैब: Notes",
    ),
)

@Composable
fun GuidedTourOverlay(
    visible: Boolean,
    steps: List<TourStep>,
    activeLanguage: TeachingLanguage,
    onStepChanged: (Int, TourStep) -> Unit = { _, _ -> },
    onComplete: () -> Unit,
    onSkip: () -> Unit,
) {
    if (steps.isEmpty()) return
    var currentIndex by remember(visible, steps) { mutableIntStateOf(0) }
    val isHindi = activeLanguage == TeachingLanguage.HINDI
    val step = steps[currentIndex.coerceIn(0, steps.lastIndex)]
    val progress = (currentIndex + 1).toFloat() / steps.size.toFloat()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(16.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary),
                tonalElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(bottom = 24.dp)
                    .testTag("guided_tour_overlay_card"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isHindi) "स्टेप ${currentIndex + 1} / ${steps.size}" else "STEP ${currentIndex + 1} OF ${steps.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = onSkip,
                            modifier = Modifier.testTag("guided_tour_skip_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close guide",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                    )

                    Text(
                        text = if (isHindi) step.titleHi else step.titleEn,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isHindi) step.hintHi else step.hintEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = (if (isHindi) "अब यहाँ टैप करें: " else "Tap here: ") +
                                    (if (isHindi) step.tapTargetHi else step.tapTargetEn),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (currentIndex > 0) {
                            OutlinedButton(
                                onClick = {
                                    val prev = currentIndex - 1
                                    currentIndex = prev
                                    onStepChanged(prev, steps[prev])
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(if (isHindi) "पीछे" else "Back")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onSkip,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(if (isHindi) "छोड़ें" else "Skip")
                            }
                        }
                        Button(
                            onClick = {
                                if (currentIndex < steps.lastIndex) {
                                    val next = currentIndex + 1
                                    currentIndex = next
                                    onStepChanged(next, steps[next])
                                } else {
                                    onComplete()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("guided_tour_next_button"),
                        ) {
                            Text(
                                text = if (currentIndex == steps.lastIndex) {
                                    if (isHindi) "समझ गया ✓" else "Got it ✓"
                                } else {
                                    if (isHindi) "अगला स्टेप →" else "Next Step →"
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
