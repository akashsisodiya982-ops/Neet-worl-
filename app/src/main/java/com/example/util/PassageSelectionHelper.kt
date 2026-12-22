package com.example.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PassageSelectionMode(val label: String) {
    LINES("Paragraph"),
    FULL_PAGE("Full Page"),
    PAGE_RANGE("Page Range"),
}

data class PassageChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val languageName: String = "",
    val bcp47Tag: String = "",
)

data class PassageExtractionResult(
    val scopeLabel: String,
    val text: String,
    val lineCount: Int,
    val pageCountScanned: Int,
    val detectedHindi: Boolean,
)

/**
 * Extracts real verbatim text across a manual range of PDF pages (inclusive, 1-based UI / 0-based internal)
 * using the existing on-device ML Kit OCR helper (supports both English/Latin and Hindi/Devanagari NCERT PDFs).
 * Safely caps to 6 pages per selection to keep phone memory low and response snappy.
 */
suspend fun extractTextFromPdfPageRange(
    context: Context,
    uri: Uri,
    fromPageIndex: Int,
    toPageIndex: Int,
    preferHindi: Boolean,
    onProgress: (Int, Int) -> Unit = { _, _ -> },
): PassageExtractionResult = withContext(Dispatchers.IO) {
    val start = minOf(fromPageIndex, toPageIndex).coerceAtLeast(0)
    val rawEnd = maxOf(fromPageIndex, toPageIndex).coerceAtLeast(start)
    val maxPages = 6
    val end = minOf(rawEnd, start + maxPages - 1)
    val total = (end - start + 1).coerceAtLeast(1)

    val combined = StringBuilder()
    var lineCount = 0
    var anyHindi = false

    for (offset in 0 until total) {
        val pageIdx = start + offset
        onProgress(offset + 1, total)
        val rendered = renderPdfPage(context, uri, pageIdx) ?: continue
        try {
            val ocr = extractPageOcrOnDevice(rendered.bitmap, preferHindi = preferHindi)
            if (ocr.detectedHindi) anyHindi = true
            if (ocr.lines.isNotEmpty()) {
                if (total > 1) {
                    if (combined.isNotEmpty()) combined.append("\n\n")
                    combined.append("[Page ${pageIdx + 1}]\n")
                }
                combined.append(ocr.lines.joinToString("\n"))
                lineCount += ocr.lines.size
            }
        } finally {
            rendered.bitmap.recycle()
        }
    }

    val scope = if (start == end) {
        "Page ${start + 1}"
    } else {
        "Pages ${start + 1}–${end + 1}"
    }
    PassageExtractionResult(
        scopeLabel = scope,
        text = combined.toString().trim(),
        lineCount = lineCount,
        pageCountScanned = total,
        detectedHindi = anyHindi,
    )
}
