package com.spentflow.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.spentflow.tracker.ui.adaptive.FoldablePosture
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.adaptive.TabletopSplitLayout
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import kotlinx.coroutines.launch

/**
 * Convenience overload of [ReceiptViewerDialog] for viewing a single receipt photo full-screen.
 *
 * @param receiptUri URI string of the receipt image to display.
 * @param merchantName Title displayed in the top bar (defaults to `"Receipt Image"`).
 * @param onDismiss Callback invoked when the dialog is closed or dismissed.
 */
@Composable
fun ReceiptViewerDialog(
    receiptUri: String,
    merchantName: String = "Receipt Image",
    onDismiss: () -> Unit
) {
    ReceiptViewerDialog(
        receiptUris = listOf(receiptUri),
        initialIndex = 0,
        merchantName = merchantName,
        onDismiss = onDismiss
    )
}

/**
 * Full-screen swipeable receipt photo viewer dialog supporting multi-photo galleries,
 * double-tap zoom (2.5x), pinch-to-zoom/pan (1x–4x), and a bottom thumbnail selector strip.
 *
 * In [FoldablePosture.Tabletop] mode, splits the UI via [TabletopSplitLayout] so the zoomable
 * receipt sits above the horizontal hinge while header, page navigation buttons, and thumbnails
 * sit comfortably on the lower half. Returns immediately without rendering if [receiptUris] is empty.
 *
 * @param receiptUris Ordered list of receipt image URI strings to browse.
 * @param initialIndex Zero-based index of the photo to display initially (clamped to valid bounds).
 * @param merchantName Title displayed in the viewer header (defaults to `"Receipt Image"`).
 * @param onDismiss Callback invoked when the dialog is closed or dismissed.
 */
@Composable
fun ReceiptViewerDialog(
    receiptUris: List<String>,
    initialIndex: Int = 0,
    merchantName: String = "Receipt Image",
    onDismiss: () -> Unit
) {
    if (receiptUris.isEmpty()) return

    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val tabletopPosture = adaptiveInfo.posture as? FoldablePosture.Tabletop

    val safeInitial = initialIndex.coerceIn(0, receiptUris.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial) { receiptUris.size }
    val scope = rememberCoroutineScope()

    @Composable
    fun TopHeaderBar() {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.8f))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = merchantName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = Color.White)
                )
                Text(
                    text = if (receiptUris.size > 1) {
                        "Photo ${pagerState.currentPage + 1} of ${receiptUris.size} • Pinch or double-tap to zoom"
                    } else {
                        "Pinch or double-tap to zoom"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(color = EmeraldPrimary)
                )
            }

            IconButton(onClick = onDismiss) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }

    @Composable
    fun ZoomableReceiptPager(modifier: Modifier = Modifier, showOverlayArrows: Boolean) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(
                state = pagerState,
                key = { page -> receiptUris[page] },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var offset by remember(page) { mutableStateOf(Offset.Zero) }
                val transformState = rememberTransformableState { _, zoomChange, panChange, _ ->
                    val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale > 1f) {
                        offset + panChange
                    } else {
                        Offset.Zero
                    }
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.DarkGray),
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        .transformable(state = transformState, enabled = scale > 1f)
                ) {
                    AsyncImage(
                        model = receiptUris[page],
                        contentDescription = "Full Receipt Photo ${page + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                }
            }

            if (showOverlayArrows && receiptUris.size > 1) {
                if (pagerState.currentPage > 0) {
                    IconButton(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = AppIcons.ChevronLeft,
                            contentDescription = "Previous Photo",
                            tint = Color.White
                        )
                    }
                }

                if (pagerState.currentPage < receiptUris.lastIndex) {
                    IconButton(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = "Next Photo",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun ThumbnailStrip() {
        if (receiptUris.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                itemsIndexed(
                    items = receiptUris,
                    key = { _, uri -> uri }
                ) { index, uri ->
                    val isSelected = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) EmeraldPrimary else Color.Gray,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Thumbnail ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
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
            color = Color.Black
        ) {
            if (tabletopPosture != null) {
                // Galaxy Z Fold 8 Flex / Tabletop Mode: Receipt photo above hinge, controls & thumbnails below
                TabletopSplitLayout(
                    posture = tabletopPosture,
                    topMediaPane = {
                        ZoomableReceiptPager(
                            modifier = Modifier.fillMaxSize(),
                            showOverlayArrows = false
                        )
                    },
                    bottomControlsPane = {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF0F172A))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            TopHeaderBar()

                            if (receiptUris.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                        },
                                        enabled = pagerState.currentPage > 0
                                    ) {
                                        Icon(imageVector = AppIcons.ChevronLeft, contentDescription = null, tint = Color.White)
                                        Text("Previous", color = Color.White)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                        },
                                        enabled = pagerState.currentPage < receiptUris.lastIndex
                                    ) {
                                        Text("Next", color = Color.White)
                                        Icon(imageVector = AppIcons.ChevronRight, contentDescription = null, tint = Color.White)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            ThumbnailStrip()
                        }
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopHeaderBar()
                    ZoomableReceiptPager(
                        modifier = Modifier.weight(1f),
                        showOverlayArrows = true
                    )
                    ThumbnailStrip()
                }
            }
        }
    }
}
