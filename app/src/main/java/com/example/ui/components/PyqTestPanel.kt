package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FullNtaSyllabus
import com.example.data.MockHistorySummary
import com.example.data.MockPostMortem
import com.example.data.MockTestSession
import com.example.data.NeetSubject
import com.example.data.PyqSourceCatalog
import com.example.util.extractPageOcrOnDevice
import com.example.util.renderPdfPage
import com.example.viewmodel.Loadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * PYQ Test & Official NTA / NCERT Source Hub:
 * 1. Verified free official links (neet.nta.nic.in, nta.ac.in/Downloads, nta.ac.in/abhyas, NCERT Exemplar).
 * 2. Attach any downloaded official PYQ PDF -> OCR extracts actual paper text -> instant +4/−1 Mock Test.
 * 3. Or pick PYQ Year(s) + Class 11 & 12 Subject/Chapters to generate a syllabus-matched PYQ-pattern test.
 */
@Composable
fun PyqTestPanel(
    mockState: Loadable<MockTestSession>,
    currentIndex: Int,
    postMortemState: Loadable<MockPostMortem>,
    history: List<MockHistorySummary>,
    preferHindi: Boolean = false,
    onStartPyqMock: (NeetSubject, Int, String, String) -> Unit,
    onStartPdfPyqMock: (String, String, Int) -> Unit,
    onSelectOption: (Int, String) -> Unit,
    onToggleFlag: (Int) -> Unit,
    onJumpQuestion: (Int) -> Unit,
    onSubmitMock: () -> Unit,
    onResetMock: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    // Once a PYQ test is live or submitted, reuse the exact same timed +4/−1 exam simulator UI.
    if (mockState is Loadable.Ready) {
        MockExamPanel(
            mockState = mockState,
            currentIndex = currentIndex,
            postMortemState = postMortemState,
            history = history,
            onStartMock = { subj, count, ch -> onStartPyqMock(subj, count, ch, "All 2018–2025") },
            onSelectOption = onSelectOption,
            onToggleFlag = onToggleFlag,
            onJumpQuestion = onJumpQuestion,
            onSubmitMock = onSubmitMock,
            onResetMock = onResetMock,
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedYear by remember { mutableStateOf(PyqSourceCatalog.yearOptions.first()) }
    var selectedSubject by remember { mutableStateOf(NeetSubject.GENERAL) }
    var selectedClassLevel by remember { mutableStateOf<Int?>(null) }
    var selectedChapterIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var questionCount by remember { mutableIntStateOf(10) }

    var attachedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var attachedPdfName by remember { mutableStateOf("") }
    var attachedStartPage by remember { mutableIntStateOf(1) }
    var isScanningPdf by remember { mutableStateOf(false) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            attachedPdfUri = uri
            attachedPdfName = uri.lastPathSegment?.substringAfterLast('/') ?: "PYQ Paper.pdf"
            attachedStartPage = 1
        }
    }

    val selectedChaptersSummary = remember(selectedChapterIds) {
        if (selectedChapterIds.isEmpty()) ""
        else FullNtaSyllabus.allChapters
            .filter { it.id in selectedChapterIds }
            .joinToString(", ") { "${it.title} (Cl ${it.classLevel})" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Official Free NTA / NIC / NCERT PYQ Links Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.HistoryEdu,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Free Official NTA / NCERT PYQ Links",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Download any free official paper PDF, then attach it below to convert into a live +4/−1 test!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                PyqSourceCatalog.officialSources.forEach { src ->
                    Surface(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, src.url.toUri()))
                            }.onFailure {
                                onShowMessage("Could not open link: ${src.url}")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pyq_source_${src.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = src.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = src.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = src.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open ${src.title}",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Attach Downloaded PYQ PDF -> Live Test Generator
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Convert Attached PYQ PDF → Live +4/−1 Test",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (attachedPdfUri == null) {
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("attach_pyq_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Attach Downloaded NTA / PYQ PDF")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = attachedPdfName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { attachedPdfUri = null; attachedPdfName = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove PDF", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Scan from Page $attachedStartPage (scans up to 3 pages)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { attachedStartPage = (attachedStartPage - 1).coerceAtLeast(1) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Previous start page")
                        }
                        IconButton(onClick = { attachedStartPage = (attachedStartPage + 1).coerceAtMost(200) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Next start page")
                        }
                    }

                    Button(
                        onClick = {
                            val uri = attachedPdfUri ?: return@Button
                            isScanningPdf = true
                            scope.launch {
                                val combined = withContext(Dispatchers.IO) {
                                    val sb = StringBuilder()
                                    val startIdx = (attachedStartPage - 1).coerceAtLeast(0)
                                    for (p in startIdx until (startIdx + 3)) {
                                        val res = renderPdfPage(context, uri, p) ?: break
                                        val lines = extractPageOcrOnDevice(res.bitmap, preferHindi = preferHindi).lines
                                        if (lines.isNotEmpty()) {
                                            sb.append("\n--- Page ${p + 1} ---\n")
                                            sb.append(lines.joinToString("\n"))
                                        }
                                        if (p + 1 >= res.pageCount) break
                                    }
                                    sb.toString().trim()
                                }
                                isScanningPdf = false
                                if (combined.length < 30) {
                                    onShowMessage("Could not extract readable questions from Page $attachedStartPage. Try another page.")
                                } else {
                                    onStartPdfPyqMock(attachedPdfName, combined, questionCount)
                                }
                            }
                        },
                        enabled = !isScanningPdf && mockState !is Loadable.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_test_from_pyq_pdf_button"),
                    ) {
                        if (isScanningPdf || mockState is Loadable.Loading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isScanningPdf) "Scanning PYQ PDF pages..." else "Building interactive test...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Test from PDF ($questionCount Qs)")
                        }
                    }
                }
            }
        }

        // 3. Year-wise + Full Class 11 & 12 Syllabus PYQ-Pattern Test Builder
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Year-wise PYQ-Pattern Test (+4 / −1)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Pick PYQ year(s) and Class 11/12 chapters below. Generates an exam-grade PYQ-pattern practice mock (+4 / −1) matched strictly to your selected syllabus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("PYQ YEAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PyqSourceCatalog.yearOptions) { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = { selectedYear = yr },
                            label = { Text(yr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ),
                            modifier = Modifier.testTag("pyq_year_${yr.lowercase().replace(" ", "_")}"),
                        )
                    }
                }

                SyllabusPickerSection(
                    selectedSubject = selectedSubject,
                    onSelectSubject = {
                        selectedSubject = it
                        selectedChapterIds = selectedChapterIds.filter { id ->
                            val ch = FullNtaSyllabus.allChapters.firstOrNull { c -> c.id == id }
                            ch != null && (it == NeetSubject.GENERAL || ch.subject == it)
                        }.toSet()
                    },
                    selectedClassLevel = selectedClassLevel,
                    onSelectClassLevel = { selectedClassLevel = it },
                    selectedChapterIds = selectedChapterIds,
                    onToggleChapter = { ch ->
                        selectedChapterIds = if (ch.id in selectedChapterIds) {
                            selectedChapterIds - ch.id
                        } else {
                            selectedChapterIds + ch.id
                        }
                    },
                    onSelectAllVisible = { visible ->
                        selectedChapterIds = selectedChapterIds + visible.map { it.id }
                    },
                    onClearChapters = { selectedChapterIds = emptySet() },
                    multiSelect = true,
                    allowAllSubjects = true,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { count ->
                        FilterChip(
                            selected = questionCount == count,
                            onClick = { questionCount = count },
                            label = { Text("$count Qs (${count * 4}m)") },
                        )
                    }
                }

                Button(
                    onClick = {
                        val scopeText = buildString {
                            append(selectedChaptersSummary)
                            if (selectedChapterIds.isEmpty() && selectedClassLevel != null) {
                                append("Class $selectedClassLevel complete syllabus")
                            }
                        }
                        onStartPyqMock(selectedSubject, questionCount, scopeText, selectedYear)
                    },
                    enabled = mockState !is Loadable.Loading && !isScanningPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_pyq_pattern_test_button"),
                ) {
                    if (mockState is Loadable.Loading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preparing PYQ test...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate PYQ Test ($selectedYear)")
                    }
                }

                if (mockState is Loadable.Error) {
                    Text(
                        text = mockState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
