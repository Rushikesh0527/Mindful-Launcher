package com.lu4p.fokuslauncher.ui.rss

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.lu4p.fokuslauncher.rss.DigestItem
import com.lu4p.fokuslauncher.rss.RssImageLoader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

private val DigestCardBg = Color(0xFF131317)
private val DigestCardBorder = Color.White.copy(alpha = 0.08f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyDigestContent(
    uiState: DailyDigestUiState,
    showImages: Boolean,
    bookmarkedIds: Set<String>,
    onRefresh: () -> Unit,
    onOpenCategoriesSettings: () -> Unit,
    onToggleBookmark: (DigestItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dateLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
    val configuredTotal = remember(uiState.categories) {
        uiState.categories.filter { it.enabled }.sumOf { it.count }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Briefing header card
            item(key = "digest_header_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF151923),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Top $configuredTotal",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                ),
                                color = Color.White,
                            )
                            Text(
                                text = buildString {
                                    append(dateLabel)
                                    val enabledNames = uiState.categories.filter { it.enabled }.map { it.name }
                                    if (enabledNames.isNotEmpty()) {
                                        append(" · ")
                                        append(enabledNames.joinToString(", "))
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            enabled = !uiState.isLoading,
                            modifier = Modifier.size(36.dp),
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh digest",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenCategoriesSettings,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Customize categories",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            if (uiState.digest.sections.isEmpty() && uiState.isLoading) {
                item(key = "digest_loading") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Curating your Daily Digest…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Fetching articles and writing clean summaries",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (uiState.digest.sections.isEmpty()) {
                item(key = "digest_empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No digest loaded yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pull down to fetch today's top stories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                var globalIndex = 0
                uiState.digest.sections.forEach { section ->
                    item(key = "digest_sec_${section.category.id}") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${section.category.emoji}  ${section.category.name}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${section.items.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (section.items.isEmpty()) {
                        item(key = "digest_empty_${section.category.id}") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = DigestCardBg,
                                modifier = Modifier.fillMaxWidth().border(0.75.dp, DigestCardBorder, RoundedCornerShape(14.dp)),
                            ) {
                                Text(
                                    text = "No matching stories found for ${section.category.name}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else {
                        val startNumber = globalIndex + 1
                        globalIndex += section.items.size
                        itemsIndexed(
                            items = section.items,
                            key = { _, item -> "digest_${section.category.id}_${item.id}" },
                        ) { idx, item ->
                            DigestStoryCard(
                                number = startNumber + idx,
                                item = item,
                                showImage = showImages && item.imageUrl.isNotBlank(),
                                isBookmarked = item.id in bookmarkedIds,
                                onOpen = { openDigestLink(context, item.link) },
                                onCopy = { copyDigestSummary(context, item) },
                                onShare = { shareDigestItem(context, item) },
                                onToggleBookmark = { onToggleBookmark(item) },
                            )
                        }
                    }
                }
            }

            item(key = "digest_bottom_pad") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DigestStoryCard(
    number: Int,
    item: DigestItem,
    showImage: Boolean,
    isBookmarked: Boolean,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val context = LocalContext.current
    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = if (showImage) RssImageLoader.peekMemory(item.imageUrl, 720) else null,
        key1 = item.imageUrl,
        key2 = showImage,
    ) {
        if (showImage && value == null) {
            value = RssImageLoader.load(context, item.imageUrl, 720)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DigestCardBg)
            .border(0.75.dp, DigestCardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
    ) {
        val bmp = imageBitmap
        if (showImage && bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
        }
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(22.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "$number",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = buildList {
                        add(item.source)
                        if (item.publishedAtMillis > 0L) add(formatDigestAge(item.publishedAtMillis))
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (item.summary.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpen)
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Read full article",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleBookmark, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save article",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(onClick = onCopy, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy summary",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(onClick = onShare, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private fun formatDigestAge(timestampMillis: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    if (mins < 1L) return "just now"
    if (mins < 60L) return "${mins}m"
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    if (hours < 24L) return "${hours}h"
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return "${days}d"
}

private fun openDigestLink(context: Context, rawUrl: String) {
    if (rawUrl.isBlank()) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, rawUrl.toUri()).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.onFailure {
        Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show()
    }
}

private fun copyDigestSummary(context: Context, item: DigestItem) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(item.title, "${item.title}\n\n${item.summary}\n\n${item.link}"))
    Toast.makeText(context, "Summary copied", Toast.LENGTH_SHORT).show()
}

private fun shareDigestItem(context: Context, item: DigestItem) {
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            putExtra(Intent.EXTRA_TEXT, "${item.title}\n\n${item.summary}\n\n${item.link}")
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share story").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
