package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deck
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Copies a photo picked via Android Photo Picker into app internal storage
 * so it remains accessible across app restarts without storage permissions.
 */
suspend fun copyPickedImageToInternalStorage(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        val coversDir = File(context.filesDir, "venue_covers").apply { mkdirs() }
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val destFile = File(coversDir, "cover_${System.currentTimeMillis()}_$uniqueSuffix.jpg")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { stream ->
                FileOutputStream(destFile).use { output ->
                    stream.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                Uri.fromFile(destFile).toString()
            } else {
                destFile.delete()
                null
            }
        } catch (_: Exception) {
            destFile.delete()
            null
        }
    }

/**
 * Reusable swipeable multi-photo carousel for event spaces.
 * Displays 1 photo at a time with left/right arrows, page counter (e.g., 1 / 3),
 * dot indicators, and an optional per-photo remove button for form editing.
 */
@Composable
fun VenuePhotoCarousel(
    imageUris: List<String>,
    spaceType: String,
    spaceName: String,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
    onRemoveAt: ((Int) -> Unit)? = null,
    testTagPrefix: String = "venue_photo"
) {
    if (imageUris.isEmpty()) {
        VenueCoverImage(
            coverImageUri = null,
            spaceType = spaceType,
            spaceName = spaceName,
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .testTag("${testTagPrefix}_empty")
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { imageUris.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(imageUris.size) {
        if (pagerState.currentPage >= imageUris.size && imageUris.isNotEmpty()) {
            pagerState.scrollToPage(imageUris.lastIndex)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(12.dp))
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("${testTagPrefix}_pager")
            ) { page ->
                val uri = imageUris.getOrNull(page)
                VenueCoverImage(
                    coverImageUri = uri,
                    spaceType = spaceType,
                    spaceName = "$spaceName photo ${page + 1}",
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top-left photo count badge
            if (imageUris.size > 1) {
                Surface(
                    color = Color.Black.copy(alpha = 0.58f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${imageUris.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Optional top-right remove photo icon button
            if (onRemoveAt != null) {
                IconButton(
                    onClick = { onRemoveAt(pagerState.currentPage) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f))
                        .testTag("${testTagPrefix}_remove_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove photo ${pagerState.currentPage + 1}",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Left / Right navigation arrows when multiple photos exist
            if (imageUris.size > 1) {
                if (pagerState.currentPage > 0) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 6.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .testTag("${testTagPrefix}_prev_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous photo",
                            tint = Color.White
                        )
                    }
                }
                if (pagerState.currentPage < imageUris.lastIndex) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .testTag("${testTagPrefix}_next_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next photo",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Compact dot indicator bar
        if (imageUris.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(imageUris.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (selected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                    )
                }
            }
        }
    }
}

/**
 * Displays a single cover picture for an event space:
 * - Real picked image URI via Coil
 * - Custom architectural sample artwork for pre-seeded spaces
 * - Clean venue-type placeholder if no image is selected yet
 */
@Composable
fun VenueCoverImage(
    coverImageUri: String?,
    spaceType: String,
    spaceName: String,
    modifier: Modifier = Modifier,
    showCaption: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        when {
            coverImageUri == "sample://ballroom" -> {
                BallroomSampleCover(showCaption = showCaption, modifier = Modifier.fillMaxSize())
            }
            coverImageUri == "sample://ballroom_2" -> {
                BallroomLoungeSampleCover(showCaption = showCaption, modifier = Modifier.fillMaxSize())
            }
            coverImageUri == "sample://loft" -> {
                LoftSampleCover(showCaption = showCaption, modifier = Modifier.fillMaxSize())
            }
            coverImageUri == "sample://loft_2" -> {
                LoftStudioSampleCover(showCaption = showCaption, modifier = Modifier.fillMaxSize())
            }
            coverImageUri == "sample://courtyard" -> {
                CourtyardSampleCover(showCaption = showCaption, modifier = Modifier.fillMaxSize())
            }
            !coverImageUri.isNullOrBlank() -> {
                AsyncImage(
                    model = coverImageUri,
                    contentDescription = "Photo for $spaceName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                DefaultVenuePlaceholder(
                    spaceType = spaceType,
                    showCaption = showCaption,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun BallroomSampleCover(
    showCaption: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF1E293B), Color(0xFF312E81), Color(0xFF78350F))
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x66F59E0B)),
                    startY = h * 0.5f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.5f),
                size = Size(w, h * 0.5f)
            )

            val archCount = 3
            val archWidth = w / (archCount + 0.8f)
            val gap = (w - archCount * archWidth) / (archCount + 1)
            for (i in 0 until archCount) {
                val left = gap + i * (archWidth + gap)
                drawRoundRect(
                    color = Color(0x33FDE68A),
                    topLeft = Offset(left, h * 0.2f),
                    size = Size(archWidth, h * 0.65f),
                    cornerRadius = CornerRadius(archWidth / 2f, archWidth / 2f)
                )
            }

            val centers = listOf(w * 0.25f, w * 0.5f, w * 0.75f)
            val radiusScale = (minOf(w, h) / 200f).coerceIn(0.35f, 1.2f)
            centers.forEach { cx ->
                drawLine(
                    color = Color(0x99FCD34D),
                    start = Offset(cx, 0f),
                    end = Offset(cx, h * 0.24f),
                    strokeWidth = 3f * radiusScale
                )
                drawCircle(
                    color = Color(0xCCFDE68A),
                    radius = 16f * radiusScale,
                    center = Offset(cx, h * 0.28f)
                )
                drawCircle(
                    color = Color(0x44FDE68A),
                    radius = 34f * radiusScale,
                    center = Offset(cx, h * 0.28f)
                )
            }
        }

        if (showCaption) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Grand Ballroom — Main Hall",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFEF3C7),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun BallroomLoungeSampleCover(
    showCaption: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF451A03), Color(0xFF78350F), Color(0xFF1E293B))
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val scale = (minOf(w, h) / 200f).coerceIn(0.35f, 1.2f)
            drawRoundRect(
                color = Color(0x2AFDE68A),
                topLeft = Offset(w * 0.1f, h * 0.16f),
                size = Size(w * 0.8f, h * 0.55f),
                cornerRadius = CornerRadius(18f * scale, 18f * scale)
            )
            drawCircle(
                color = Color(0x88FBBF24),
                radius = 28f * scale,
                center = Offset(w * 0.35f, h * 0.44f)
            )
            drawCircle(
                color = Color(0x66FDE68A),
                radius = 22f * scale,
                center = Offset(w * 0.65f, h * 0.44f)
            )
        }
        if (showCaption) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Grand Ballroom — Reception Lounge",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFEF3C7),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LoftSampleCover(
    showCaption: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF0F766E), Color(0xFF1E3A8A), Color(0xFF334155))
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val beam = Path().apply {
                moveTo(w * 0.15f, 0f)
                lineTo(w * 0.55f, 0f)
                lineTo(w * 0.85f, h)
                lineTo(w * 0.35f, h)
                close()
            }
            drawPath(beam, color = Color(0x28E0F2FE))

            val gridLeft = w * 0.52f
            val gridTop = h * 0.14f
            val gridW = w * 0.38f
            val gridH = h * 0.68f
            drawRoundRect(
                color = Color(0x33FFFFFF),
                topLeft = Offset(gridLeft, gridTop),
                size = Size(gridW, gridH),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawLine(
                color = Color(0x55FFFFFF),
                start = Offset(gridLeft + gridW / 2f, gridTop),
                end = Offset(gridLeft + gridW / 2f, gridTop + gridH),
                strokeWidth = 3f
            )
            drawLine(
                color = Color(0x55FFFFFF),
                start = Offset(gridLeft, gridTop + gridH / 2f),
                end = Offset(gridLeft + gridW, gridTop + gridH / 2f),
                strokeWidth = 3f
            )
        }

        if (showCaption) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Creative Loft — Daylight Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE0F2FE),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LoftStudioSampleCover(
    showCaption: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF115E59), Color(0xFF0F766E), Color(0xFF1E293B))
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = Color(0x26CCFBF1),
                topLeft = Offset(w * 0.08f, h * 0.22f),
                size = Size(w * 0.36f, h * 0.52f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = Color(0x33E0F2FE),
                topLeft = Offset(w * 0.52f, h * 0.22f),
                size = Size(w * 0.38f, h * 0.52f),
                cornerRadius = CornerRadius(14f, 14f)
            )
        }
        if (showCaption) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Creative Loft — Modular Workspace",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE0F2FE),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CourtyardSampleCover(
    showCaption: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF064E3B), Color(0xFF0F766E), Color(0xFFD97706))
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Twilight terrace horizon & lawn
            drawRect(
                color = Color(0xFF065F46),
                topLeft = Offset(0f, h * 0.66f),
                size = Size(w, h * 0.34f)
            )

            // Pergola beams
            drawRect(
                color = Color(0x99FDE68A),
                topLeft = Offset(w * 0.12f, h * 0.24f),
                size = Size(w * 0.76f, h * 0.045f)
            )
            drawRect(
                color = Color(0x88FDE68A),
                topLeft = Offset(w * 0.16f, h * 0.24f),
                size = Size(w * 0.03f, h * 0.44f)
            )
            drawRect(
                color = Color(0x88FDE68A),
                topLeft = Offset(w * 0.81f, h * 0.24f),
                size = Size(w * 0.03f, h * 0.44f)
            )

            // Warm string canopy lights
            val bulbs = 7
            for (i in 0 until bulbs) {
                val frac = (i + 1f) / (bulbs + 1f)
                val x = w * (0.14f + frac * 0.72f)
                val sag = kotlin.math.sin(frac * Math.PI).toFloat() * (h * 0.12f)
                val y = h * 0.30f + sag
                drawCircle(
                    color = Color(0x55FDE68A),
                    radius = h * 0.065f,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color(0xFFFEF3C7),
                    radius = h * 0.025f,
                    center = Offset(x, y)
                )
            }
        }
        if (showCaption) {
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Sunset Garden Courtyard",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFEF3C7),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun DefaultVenuePlaceholder(
    spaceType: String,
    showCaption: Boolean = true,
    modifier: Modifier = Modifier
) {
    val icon = when (spaceType) {
        "Outdoor" -> Icons.Default.Deck
        "Hybrid" -> Icons.Default.Apartment
        else -> Icons.Default.MeetingRoom
    }
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                modifier = Modifier.size(if (showCaption) 36.dp else 28.dp)
            )
            if (showCaption) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$spaceType Event Space",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
