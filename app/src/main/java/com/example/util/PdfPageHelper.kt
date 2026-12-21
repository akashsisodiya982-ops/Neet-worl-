package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import androidx.core.graphics.createBitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizerOptionsInterface
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class PdfRenderResult(
    val bitmap: Bitmap,
    val pageCount: Int,
    val pageIndex: Int,
)

/**
 * Normalized bounding rectangle (0f..1f) over the rendered PDF page bitmap
 * so the reader can highlight the exact printed book line currently being read aloud.
 */
data class PdfLineBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class PdfOcrResult(
    val lines: List<String>,
    val lineBoxes: List<PdfLineBox>,
    val detectedHindi: Boolean,
)

suspend fun getPdfPageCount(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.pageCount
            }
        } ?: 0
    } catch (e: Exception) {
        Log.e("PdfPageHelper", "Failed to read PDF page count", e)
        0
    }
}

suspend fun renderPdfPage(
    context: Context,
    uri: Uri,
    pageIndex: Int,
    targetWidth: Int = 1200,
): PdfRenderResult? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) return@withContext null
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val ratio = targetWidth.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val bmpWidth = targetWidth.coerceAtLeast(320)
                    val bmpHeight = (page.height * ratio).toInt().coerceIn(320, 2400)
                    val bitmap = createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PdfRenderResult(
                        bitmap = bitmap,
                        pageCount = renderer.pageCount,
                        pageIndex = safeIndex,
                    )
                }
            }
        }
    } catch (e: Exception) {
        Log.e("PdfPageHelper", "Failed to render PDF page $pageIndex", e)
        null
    }
}

private val BOILERPLATE_REGEX = Regex(
    "^(?:reprint\\s*\\d{4}[-–]\\d{2,4}|rationalised\\s*\\d{4}[-–]\\d{2,4}|not\\s+to\\s+be\\s+republished|©?\\s*ncert|पुनर्मुद्रण.*|प्रकाशन.*|\\d+)$",
    RegexOption.IGNORE_CASE,
)

private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.?!।॥])\\s+")

/**
 * Extracts exact word-for-word sentences AND normalized bounding boxes from a rendered PDF page
 * locally on-device via ML Kit OCR (supports both English/Latin and Hindi/Devanagari NCERT PDFs).
 * Never sends copyrighted textbook pages to Gemini for verbatim copying, avoiding RECITATION stops
 * while guaranteeing the voice reads the EXACT text printed on the visible book page.
 */
suspend fun extractPageOcrOnDevice(
    bitmap: Bitmap,
    preferHindi: Boolean = false,
): PdfOcrResult = withContext(Dispatchers.Default) {
    val pageW = bitmap.width.toFloat().coerceAtLeast(1f)
    val pageH = bitmap.height.toFloat().coerceAtLeast(1f)

    val chosenText: Text?
    val isHindiResult: Boolean

    if (preferHindi) {
        val deva = recognizeTextSuspending(bitmap, DevanagariTextRecognizerOptions.Builder().build())
        val devaScore = scoreDevanagari(deva)
        if (deva != null && devaScore >= 25) {
            chosenText = deva
            isHindiResult = true
        } else {
            val latin = recognizeTextSuspending(bitmap, TextRecognizerOptions.DEFAULT_OPTIONS)
            val latinScore = scoreLatin(latin)
            if (deva != null && devaScore >= latinScore / 2 && devaScore > 0) {
                chosenText = deva
                isHindiResult = true
            } else {
                chosenText = latin ?: deva
                isHindiResult = deva != null && chosenText === deva && devaScore > 0
            }
        }
    } else {
        val latin = recognizeTextSuspending(bitmap, TextRecognizerOptions.DEFAULT_OPTIONS)
        val latinLines = latin?.textBlocks?.sumOf { it.lines.size } ?: 0
        val latinScore = scoreLatin(latin)
        // If Latin OCR looks sparse or noisy, try Devanagari OCR (handles Hindi medium PDFs even when app UI is English/Hinglish)
        if (latin == null || latinLines < 4 || latinScore < 40) {
            val deva = recognizeTextSuspending(bitmap, DevanagariTextRecognizerOptions.Builder().build())
            val devaScore = scoreDevanagari(deva)
            if (deva != null && devaScore >= 25 && devaScore > latinScore / 2) {
                chosenText = deva
                isHindiResult = true
            } else {
                chosenText = latin ?: deva
                isHindiResult = deva != null && chosenText === deva && devaScore > 0
            }
        } else {
            chosenText = latin
            isHindiResult = false
        }
    }

    if (chosenText == null) return@withContext PdfOcrResult(emptyList(), emptyList(), false)
    parseBlocksToLinesAndBoxes(chosenText, pageW, pageH, isHindiResult)
}

suspend fun extractTextLinesOnDevice(bitmap: Bitmap, preferHindi: Boolean = false): List<String> =
    extractPageOcrOnDevice(bitmap, preferHindi).lines

private fun scoreDevanagari(visionText: Text?): Int {
    if (visionText == null) return 0
    return visionText.text.count { it in '\u0900'..'\u097F' }
}

private fun scoreLatin(visionText: Text?): Int {
    if (visionText == null) return 0
    return visionText.text.count { it in 'a'..'z' || it in 'A'..'Z' }
}

private fun parseBlocksToLinesAndBoxes(
    visionText: Text,
    pageW: Float,
    pageH: Float,
    isHindiResult: Boolean,
): PdfOcrResult {
    val topMargin = pageH * 0.03f
    val bottomMargin = pageH * 0.96f

    // Filter out tiny margin artifacts, page numbers, and NCERT print-year footers
    val cleanBlocks = visionText.textBlocks.filter { block ->
        val box = block.boundingBox ?: return@filter false
        val raw = block.text.trim()
        if (raw.length < 3) return@filter false
        if (box.bottom < topMargin || box.top > bottomMargin) return@filter false
        if (BOILERPLATE_REGEX.matches(raw.replace(Regex("\\s+"), " "))) return@filter false
        true
    }
    if (cleanBlocks.isEmpty()) return PdfOcrResult(emptyList(), emptyList(), isHindiResult)

    // Handle NCERT two-column layouts cleanly while preserving normal single-column reading order
    val leftCol = mutableListOf<Text.TextBlock>()
    val rightCol = mutableListOf<Text.TextBlock>()
    val wideTop = mutableListOf<Text.TextBlock>()
    val wideBottom = mutableListOf<Text.TextBlock>()

    val looksTwoColumn = cleanBlocks.count { b ->
        val box = b.boundingBox ?: return@count false
        box.width() < pageW * 0.48f
    } >= 3

    if (looksTwoColumn) {
        val midX = pageW * 0.5f
        for (block in cleanBlocks) {
            val box = block.boundingBox ?: continue
            val isLeft = box.right <= pageW * 0.56f && box.centerX() < midX
            val isRight = box.left >= pageW * 0.44f && box.centerX() >= midX
            when {
                isLeft -> leftCol.add(block)
                isRight -> rightCol.add(block)
                box.top < pageH * 0.30f -> wideTop.add(block)
                else -> wideBottom.add(block)
            }
        }
        wideTop.sortBy { it.boundingBox?.top ?: 0 }
        leftCol.sortBy { it.boundingBox?.top ?: 0 }
        rightCol.sortBy { it.boundingBox?.top ?: 0 }
        wideBottom.sortBy { it.boundingBox?.top ?: 0 }
    } else {
        wideTop.addAll(cleanBlocks.sortedBy { it.boundingBox?.top ?: 0 })
    }

    val orderedBlocks = wideTop + leftCol + rightCol + wideBottom
    val resultLines = mutableListOf<String>()
    val resultBoxes = mutableListOf<PdfLineBox>()

    for (block in orderedBlocks) {
        val rawOcrLines = block.lines
            .filter { it.text.trim().isNotBlank() && !BOILERPLATE_REGEX.matches(it.text.trim()) }
        if (rawOcrLines.isEmpty()) continue

        // Build paragraph string while tracking character-range -> bounding box mapping so every
        // extracted sentence gets an accurate highlight box right on the open PDF page image.
        val builder = StringBuilder()
        val spans = mutableListOf<Pair<IntRange, Rect>>()

        for (ocrLine in rawOcrLines) {
            val lineText = ocrLine.text.trim()
            val rect = ocrLine.boundingBox ?: block.boundingBox ?: continue
            val startIdx: Int
            if (builder.isEmpty()) {
                startIdx = 0
                builder.append(lineText)
            } else if (builder.endsWith("-") && lineText.firstOrNull()?.isLowerCase() == true) {
                builder.deleteCharAt(builder.length - 1)
                startIdx = builder.length
                builder.append(lineText)
            } else {
                builder.append(' ')
                startIdx = builder.length
                builder.append(lineText)
            }
            val endIdx = (builder.length - 1).coerceAtLeast(startIdx)
            spans.add((startIdx..endIdx) to rect)
        }

        val paragraphRaw = builder.toString()
        if (paragraphRaw.trim().length < 4) continue

        // Split paragraph into crisp verbatim sentences while retaining original char offsets
        val sentenceSlices = mutableListOf<Pair<String, IntRange>>()
        var cursor = 0
        for (match in SENTENCE_SPLIT_REGEX.findAll(paragraphRaw)) {
            val end = match.range.first
            val slice = paragraphRaw.substring(cursor, end).trim()
            if (slice.isNotEmpty()) {
                val trimStart = paragraphRaw.indexOf(slice, cursor).coerceAtLeast(cursor)
                sentenceSlices.add(slice to (trimStart..(trimStart + slice.length - 1)))
            }
            cursor = match.range.last + 1
        }
        if (cursor < paragraphRaw.length) {
            val slice = paragraphRaw.substring(cursor).trim()
            if (slice.isNotEmpty()) {
                val trimStart = paragraphRaw.indexOf(slice, cursor).coerceAtLeast(cursor)
                sentenceSlices.add(slice to (trimStart..(trimStart + slice.length - 1)))
            }
        }

        var bufferText = StringBuilder()
        var bufferStart = -1
        var bufferEnd = -1

        fun flushBuffer() {
            val item = bufferText.toString().replace(Regex("\\s+"), " ").trim()
            if (item.length >= 4 && !BOILERPLATE_REGEX.matches(item)) {
                val box = mergeBoxesForRange(spans, bufferStart..bufferEnd, block.boundingBox, pageW, pageH)
                resultLines.add(item)
                resultBoxes.add(box)
            }
            bufferText.clear()
            bufferStart = -1
            bufferEnd = -1
        }

        for ((rawSent, range) in sentenceSlices) {
            val s = rawSent.replace(Regex("\\s+"), " ").trim()
            if (s.isEmpty() || BOILERPLATE_REGEX.matches(s)) continue
            if (s.length < 18 && bufferText.isNotEmpty()) {
                bufferText.append(' ').append(s)
                bufferEnd = range.last
            } else {
                if (bufferText.isNotEmpty()) {
                    flushBuffer()
                }
                bufferText.append(s)
                bufferStart = range.first
                bufferEnd = range.last
            }
        }
        if (bufferText.isNotEmpty()) {
            flushBuffer()
        }
    }

    val finalHasHindi = isHindiResult || resultLines.take(6).any { line -> line.any { it in '\u0900'..'\u097F' } }
    return PdfOcrResult(resultLines, resultBoxes, finalHasHindi)
}

private fun mergeBoxesForRange(
    spans: List<Pair<IntRange, Rect>>,
    targetRange: IntRange,
    fallback: Rect?,
    pageW: Float,
    pageH: Float,
): PdfLineBox {
    var left = Int.MAX_VALUE
    var top = Int.MAX_VALUE
    var right = Int.MIN_VALUE
    var bottom = Int.MIN_VALUE
    var found = false

    for ((spanRange, rect) in spans) {
        val overlaps = spanRange.first <= targetRange.last && spanRange.last >= targetRange.first
        if (overlaps) {
            found = true
            left = minOf(left, rect.left)
            top = minOf(top, rect.top)
            right = maxOf(right, rect.right)
            bottom = maxOf(bottom, rect.bottom)
        }
    }

    val r = if (found) Rect(left, top, right, bottom) else (fallback ?: Rect(0, 0, pageW.toInt(), pageH.toInt()))
    return PdfLineBox(
        left = (r.left / pageW).coerceIn(0f, 1f),
        top = (r.top / pageH).coerceIn(0f, 1f),
        right = (r.right / pageW).coerceIn(0f, 1f),
        bottom = (r.bottom / pageH).coerceIn(0f, 1f),
    )
}

private suspend fun recognizeTextSuspending(
    bitmap: Bitmap,
    options: TextRecognizerOptionsInterface,
): Text? = suspendCancellableCoroutine { cont ->
    val recognizer = TextRecognition.getClient(options)
    val image = InputImage.fromBitmap(bitmap, 0)
    recognizer.process(image)
        .addOnSuccessListener { result ->
            recognizer.close()
            if (cont.isActive) cont.resume(result)
        }
        .addOnFailureListener { e ->
            Log.w("PdfPageHelper", "ML Kit OCR failed on PDF page (${options.javaClass.simpleName})", e)
            recognizer.close()
            if (cont.isActive) cont.resume(null)
        }
    cont.invokeOnCancellation {
        try {
            recognizer.close()
        } catch (_: Exception) { }
    }
}
