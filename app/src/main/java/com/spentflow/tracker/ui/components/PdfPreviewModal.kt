package com.spentflow.tracker.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.createBitmap
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.ui.adaptive.FoldablePosture
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.adaptive.TabletopSplitLayout
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Thread-safe handle wrapping an open [ParcelFileDescriptor] and Android [PdfRenderer].
 *
 * Synchronizes page rendering via [mutex] and tracks disposal via [isClosed] so background
 * `Dispatchers.IO` render jobs never access a closed renderer.
 *
 * @property fileDescriptor Read-only descriptor backing [renderer].
 * @property renderer Active Android [PdfRenderer] instance.
 */
private class PdfRenderSession(
    val fileDescriptor: ParcelFileDescriptor,
    val renderer: PdfRenderer
) {
    /** Coroutine mutex serializing `PdfRenderer.openPage` calls (required because [PdfRenderer] is not thread-safe). */
    val mutex = Mutex()

    /** Volatile disposal flag checked before opening pages on background threads. */
    @Volatile
    var isClosed = false

    /**
     * Marks the session closed and safely releases both [renderer] and [fileDescriptor],
     * suppressing any cleanup exceptions.
     */
    fun close() {
        isClosed = true
        try {
            renderer.close()
        } catch (_: Exception) {
            // Ignore cleanup errors on already-closed renderer
        }
        try {
            fileDescriptor.close()
        } catch (_: Exception) {
            // Ignore cleanup errors on already-closed descriptor
        }
    }
}

/**
 * Full-screen modal dialog for previewing and sharing a generated PDF report.
 *
 * Opens [pdfFile] and rasterizes individual pages off the main thread on `Dispatchers.IO`
 * (capped at 2448x3264 px for crisp rendering on large foldable displays), recycling previous
 * bitmaps automatically and closing the underlying [PdfRenderer] on dismissal.
 * Adapts to [FoldablePosture.Tabletop] using [TabletopSplitLayout] to show the rendered page
 * above the fold crease and page/share controls below.
 *
 * @param pdfFile Local PDF [File] to open and preview.
 * @param onDismiss Callback invoked when the user closes or dismisses the modal.
 * @param onShare Callback invoked when the user taps the Share PDF action.
 */
@Composable
fun PdfPreviewModal(
    pdfFile: File,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val tabletopPosture = adaptiveInfo.posture as? FoldablePosture.Tabletop

    var currentPageIndex by rememberSaveable(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var pageCount by remember(pdfFile.absolutePath) { mutableIntStateOf(0) }
    var currentBitmap by remember(pdfFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var errorMessage by remember(pdfFile.absolutePath) { mutableStateOf<String?>(null) }
    var session by remember(pdfFile.absolutePath) { mutableStateOf<PdfRenderSession?>(null) }

    // Open PdfRenderer once per file off the main thread
    LaunchedEffect(pdfFile) {
        errorMessage = null
        val opened = withContext(Dispatchers.IO) {
            try {
                val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(fd)
                PdfRenderSession(fd, renderer)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.w("PdfPreviewModal", "Failed to open PDF: ${e.javaClass.simpleName}")
                }
                null
            }
        }
        if (opened == null || opened.renderer.pageCount <= 0) {
            opened?.close()
            pageCount = 0
            errorMessage = "Unable to preview this PDF document."
        } else {
            session = opened
            pageCount = opened.renderer.pageCount
            currentPageIndex = currentPageIndex.coerceIn(0, opened.renderer.pageCount - 1)
        }
    }

    // Render requested page on Dispatchers.IO (up to QXGA+ bounds for crisp inner display viewing)
    LaunchedEffect(session, currentPageIndex) {
        val activeSession = session ?: return@LaunchedEffect
        val total = activeSession.renderer.pageCount
        if (total <= 0) return@LaunchedEffect
        val validIndex = currentPageIndex.coerceIn(0, total - 1)

        val rendered: Bitmap? = withContext(Dispatchers.IO) {
            activeSession.mutex.withLock {
                if (activeSession.isClosed) return@withLock null
                try {
                    activeSession.renderer.openPage(validIndex).use { page ->
                        val targetWidth = (page.width * 3).coerceAtMost(2448)
                        val targetHeight = (page.height * 3).coerceAtMost(3264)
                        val bitmap = createBitmap(targetWidth, targetHeight)
                        val canvas = android.graphics.Canvas(bitmap)
                        canvas.drawColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) {
                        Log.w("PdfPreviewModal", "Failed to render page: ${e.javaClass.simpleName}")
                    }
                    null
                } catch (_: OutOfMemoryError) {
                    null
                }
            }
        }

        if (rendered != null) {
            val previous = currentBitmap
            currentBitmap = rendered
            if (previous != null && previous !== rendered && !previous.isRecycled) {
                previous.recycle()
            }
        } else if (currentBitmap == null) {
            errorMessage = "Failed to render PDF page."
        }
    }

    // Close renderer and recycle final bitmap when modal is dismissed or file changes
    DisposableEffect(pdfFile) {
        onDispose {
            val bitmapToRecycle = currentBitmap
            currentBitmap = null
            if (bitmapToRecycle != null && !bitmapToRecycle.isRecycled) {
                bitmapToRecycle.recycle()
            }
            session?.close()
            session = null
        }
    }

    @Composable
    fun PdfCanvasPane(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(Color(0xFF334155))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bitmap = currentBitmap
            when {
                bitmap != null && !bitmap.isRecycled -> {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "PDF Page ${currentPageIndex + 1}",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                errorMessage != null -> {
                    Text(text = errorMessage!!, color = Color.White)
                }
                else -> {
                    CircularProgressIndicator(color = EmeraldPrimary)
                }
            }
        }
    }

    @Composable
    fun PageStepperRow() {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (currentPageIndex > 0) currentPageIndex-- },
                enabled = pageCount > 0 && currentPageIndex > 0
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Page")
            }

            Text(
                text = if (pageCount > 0) "Page ${currentPageIndex + 1} of $pageCount" else "No pages",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            )

            IconButton(
                onClick = { if (currentPageIndex < pageCount - 1) currentPageIndex++ },
                enabled = pageCount > 0 && currentPageIndex < pageCount - 1
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Page")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
            color = MaterialTheme.colorScheme.background
        ) {
            if (tabletopPosture != null) {
                // Galaxy Z Fold 8 Flex / Tabletop Mode: PDF page above hinge, toolbar & page stepper below
                TabletopSplitLayout(
                    posture = tabletopPosture,
                    topMediaPane = {
                        PdfCanvasPane(modifier = Modifier.fillMaxSize())
                    },
                    bottomControlsPane = {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PDF Preview",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                IconButton(onClick = onDismiss) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                                }
                            }

                            PageStepperRow()

                            Button(
                                onClick = onShare,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share PDF Report", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onDismiss) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PDF Preview",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        TextButton(onClick = onShare) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = "Share PDF", tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share PDF", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }

                    PdfCanvasPane(modifier = Modifier.weight(1f))
                    PageStepperRow()
                }
            }
        }
    }
}
