package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import com.example.data.ReaderVoiceLanguage
import com.example.util.PdfLineBox

/**
 * Always-visible PDF book viewer kept pinned above (on phones) or beside (on tablets)
 * the line-by-line reader so the student always sees the real NCERT page while Prof. NEET
 * reads each exact printed line aloud and highlights it directly on the page.
 */
@Composable
fun PinnedPdfBookViewer(
    renderedBitmap: Bitmap?,
    isRenderingPage: Boolean,
    currentPageIndex: Int,
    totalPages: Int,
    activeLineIndex: Int,
    lineBoxes: List<PdfLineBox>,
    isSpeaking: Boolean,
    voiceLanguage: ReaderVoiceLanguage,
    isLoadingLines: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onReadThisPage: () -> Unit,
    onAttachPdf: () -> Unit,
    onStartGuide: () -> Unit,
    modifier: Modifier = Modifier,
    fillHeightMode: Boolean = false,
    isPausedForDoubt: Boolean = false,
    selectedRange: IntRange? = null,
    isRangePickMode: Boolean = false,
    rangePickStart: Int? = null,
    onOpenSelectStudy: (() -> Unit)? = null,
    onTapLine: ((Int) -> Unit)? = null,
) {
    // 0 = Split (default ~230dp), 1 = Expanded (~390dp scrollable), 2 = Collapsed bar
    var sizeMode by remember { mutableIntStateOf(0) }
    val activeBox = lineBoxes.getOrNull(activeLineIndex)
    val highlightBase = if (isPausedForDoubt) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
    val highlightFill = highlightBase.copy(alpha = if (isSpeaking) 0.28f else if (isPausedForDoubt) 0.24f else 0.18f)
    val highlightStroke = highlightBase
    val selectionFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
    val selectionStroke = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Book Toolbar (always visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp).size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (renderedBitmap != null) {
                        "Book Page ${currentPageIndex + 1}/${totalPages.coerceAtLeast(1)}"
                    } else {
                        "NCERT Book Viewer"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (renderedBitmap != null) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = currentPageIndex > 0,
                        modifier = Modifier.testTag("pdf_prev_page_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.NavigateBefore,
                            contentDescription = "Previous page",
                        )
                    }
                    IconButton(
                        onClick = onNextPage,
                        enabled = currentPageIndex < totalPages - 1,
                        modifier = Modifier.testTag("pdf_next_page_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = "Next page",
                        )
                    }
                    if (!fillHeightMode) {
                        IconButton(
                            onClick = { sizeMode = if (sizeMode == 1) 0 else 1 },
                            modifier = Modifier.testTag("pdf_expand_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (sizeMode == 1) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (sizeMode == 1) "Switch to split view" else "Expand book page",
                            )
                        }
                        IconButton(
                            onClick = { sizeMode = if (sizeMode == 2) 0 else 2 },
                            modifier = Modifier.testTag("pdf_collapse_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (sizeMode == 2) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                contentDescription = if (sizeMode == 2) "Show book page" else "Hide book page",
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = fillHeightMode || sizeMode != 2) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isRenderingPage) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (fillHeightMode) 320.dp else 180.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (renderedBitmap != null) {
                        val pageRatio = (renderedBitmap.width.toFloat() / renderedBitmap.height.toFloat().coerceAtLeast(1f))
                            .coerceIn(0.55f, 1.4f)
                        val maxBoxHeight: Dp = when {
                            fillHeightMode -> 640.dp
                            sizeMode == 1 -> 390.dp
                            else -> 225.dp
                        }

                        if (sizeMode == 1 || fillHeightMode) {
                            // Full-width scrollable book page with crisp live line highlight box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (fillHeightMode) Modifier.weight(1f, fill = false)
                                        else Modifier.height(maxBoxHeight)
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                BookPageWithHighlight(
                                    bitmap = renderedBitmap,
                                    activeBox = activeBox,
                                    lineBoxes = lineBoxes,
                                    selectedRange = selectedRange,
                                    selectionFill = selectionFill,
                                    selectionStroke = selectionStroke,
                                    highlightFill = highlightFill,
                                    highlightStroke = highlightStroke,
                                    pageNumber = currentPageIndex + 1,
                                    onTapLine = onTapLine,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(pageRatio),
                                )
                            }
                        } else {
                            // Compact split-view page centered so the whole open page stays visible
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(maxBoxHeight)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val fitWidth = (maxHeight.value * pageRatio).dp.coerceAtMost(maxWidth)
                                BookPageWithHighlight(
                                    bitmap = renderedBitmap,
                                    activeBox = activeBox,
                                    lineBoxes = lineBoxes,
                                    selectedRange = selectedRange,
                                    selectionFill = selectionFill,
                                    selectionStroke = selectionStroke,
                                    highlightFill = highlightFill,
                                    highlightStroke = highlightStroke,
                                    pageNumber = currentPageIndex + 1,
                                    onTapLine = onTapLine,
                                    modifier = Modifier
                                        .width(fitWidth)
                                        .height(maxBoxHeight),
                                )
                            }
                        }

                        if (isRangePickMode) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (rangePickStart == null) {
                                        "Tap START line directly on the PDF page above"
                                    } else {
                                        "Start: Line ${rangePickStart + 1} — now tap END line on the PDF"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onReadThisPage,
                                enabled = !isLoadingLines,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("extract_pdf_lines_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Read & Explain",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (onOpenSelectStudy != null) {
                                OutlinedButton(
                                    onClick = onOpenSelectStudy,
                                    enabled = !isLoadingLines,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_select_study_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.SelectAll,
                                        contentDescription = "Select paragraph or page range",
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (selectedRange != null) {
                                            "L${selectedRange.first + 1}–${selectedRange.last + 1}"
                                        } else {
                                            "Select"
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Attach an official NCERT PDF to see the open book page while Prof. NEET reads every line word-for-word and explains in ${voiceLanguage.displayName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onAttachPdf,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Attach PDF")
                            }
                            Button(
                                onClick = onStartGuide,
                                enabled = !isLoadingLines,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("load_guided_lines_button"),
                            ) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Guide")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookPageWithHighlight(
    bitmap: Bitmap,
    activeBox: PdfLineBox?,
    lineBoxes: List<PdfLineBox>,
    highlightFill: Color,
    highlightStroke: Color,
    pageNumber: Int,
    modifier: Modifier = Modifier,
    selectedRange: IntRange? = null,
    selectionFill: Color = Color.Transparent,
    selectionStroke: Color = Color.Transparent,
    onTapLine: ((Int) -> Unit)? = null,
) {
    val tapModifier = if (onTapLine != null && lineBoxes.isNotEmpty()) {
        Modifier.pointerInput(bitmap, lineBoxes, onTapLine) {
            detectTapGestures { offset ->
                val bmpRatio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
                val canvasW = size.width.toFloat().coerceAtLeast(1f)
                val canvasH = size.height.toFloat().coerceAtLeast(1f)
                val canvasRatio = canvasW / canvasH
                val drawW: Float
                val drawH: Float
                val offsetX: Float
                val offsetY: Float
                if (bmpRatio > canvasRatio) {
                    drawW = canvasW
                    drawH = canvasW / bmpRatio
                    offsetX = 0f
                    offsetY = (canvasH - drawH) / 2f
                } else {
                    drawH = canvasH
                    drawW = canvasH * bmpRatio
                    offsetX = (canvasW - drawW) / 2f
                    offsetY = 0f
                }
                val nx = (offset.x - offsetX) / drawW
                val ny = (offset.y - offsetY) / drawH
                if (nx !in -0.05f..1.05f || ny !in -0.02f..1.02f) return@detectTapGestures
                val exactIdx = lineBoxes.indexOfFirst { box ->
                    ny in (box.top - 0.012f)..(box.bottom + 0.012f) &&
                        nx in (box.left - 0.04f)..(box.right + 0.04f)
                }
                val resolvedIdx = if (exactIdx >= 0) {
                    exactIdx
                } else {
                    val nearest = lineBoxes.withIndex().minByOrNull { (_, box) ->
                        val midY = (box.top + box.bottom) / 2f
                        abs(midY - ny)
                    }
                    val bestDist = nearest?.let { abs(((it.value.top + it.value.bottom) / 2f) - ny) } ?: 1f
                    if (bestDist <= 0.07f) nearest?.index ?: -1 else -1
                }
                if (resolvedIdx >= 0) {
                    onTapLine(resolvedIdx)
                }
            }
        }
    } else {
        Modifier
    }

    Box(modifier = modifier.then(tapModifier)) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "NCERT PDF page $pageNumber — tap any line to stop AI and ask a doubt",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (activeBox != null || (selectedRange != null && lineBoxes.isNotEmpty())) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bmpRatio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
                val canvasRatio = size.width / size.height.coerceAtLeast(1f)
                val drawW: Float
                val drawH: Float
                val offsetX: Float
                val offsetY: Float
                if (bmpRatio > canvasRatio) {
                    drawW = size.width
                    drawH = size.width / bmpRatio
                    offsetX = 0f
                    offsetY = (size.height - drawH) / 2f
                } else {
                    drawH = size.height
                    drawW = size.height * bmpRatio
                    offsetX = (size.width - drawW) / 2f
                    offsetY = 0f
                }

                val padX = 4f
                val padY = 2f

                // Draw manual selected range band first
                if (selectedRange != null && lineBoxes.isNotEmpty()) {
                    for (idx in selectedRange) {
                        val box = lineBoxes.getOrNull(idx) ?: continue
                        val left = (offsetX + box.left * drawW - padX).coerceAtLeast(offsetX)
                        val top = (offsetY + box.top * drawH - padY).coerceAtLeast(offsetY)
                        val right = (offsetX + box.right * drawW + padX).coerceAtMost(offsetX + drawW)
                        val bottom = (offsetY + box.bottom * drawH + padY).coerceAtMost(offsetY + drawH)
                        drawRoundRect(
                            color = selectionFill,
                            topLeft = Offset(left, top),
                            size = Size((right - left).coerceAtLeast(6f), (bottom - top).coerceAtLeast(6f)),
                            cornerRadius = CornerRadius(5f, 5f),
                        )
                        drawRoundRect(
                            color = selectionStroke.copy(alpha = 0.7f),
                            topLeft = Offset(left, top),
                            size = Size((right - left).coerceAtLeast(6f), (bottom - top).coerceAtLeast(6f)),
                            cornerRadius = CornerRadius(5f, 5f),
                            style = Stroke(width = 1.5f),
                        )
                    }
                }

                if (activeBox != null) {
                    val left = (offsetX + activeBox.left * drawW - padX).coerceAtLeast(offsetX)
                    val top = (offsetY + activeBox.top * drawH - padY).coerceAtLeast(offsetY)
                    val right = (offsetX + activeBox.right * drawW + padX).coerceAtMost(offsetX + drawW)
                    val bottom = (offsetY + activeBox.bottom * drawH + padY).coerceAtMost(offsetY + drawH)
                    val w = (right - left).coerceAtLeast(6f)
                    val h = (bottom - top).coerceAtLeast(6f)

                    drawRoundRect(
                        color = highlightFill,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawRoundRect(
                        color = highlightStroke,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 2.5f),
                    )
                }
            }
        }
    }
}
