package com.lu4p.fokuslauncher.ui.rss

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.rss.RssArticle
import com.lu4p.fokuslauncher.rss.RssImageLoader
import com.lu4p.fokuslauncher.rss.RssPresetFeed
import com.lu4p.fokuslauncher.rss.RssPresetFeeds
import com.lu4p.fokuslauncher.ui.components.FokusAlertDialog
import com.lu4p.fokuslauncher.ui.components.FokusBottomSheet
import com.lu4p.fokuslauncher.ui.components.FokusTextButton
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private val RssCanvasColor = Color(0xFF09090B)
private val RssCardSurface = Color(0xFF131317)
private val RssCardBorder = Color.White.copy(alpha = 0.07f)

private val SourceAccentPalette = listOf(
    Color(0xFF38BDF8),
    Color(0xFFA78BFA),
    Color(0xFF34D399),
    Color(0xFFFBBF24),
    Color(0xFFFB7185),
    Color(0xFF60A5FA),
    Color(0xFFF97316),
)

private fun sourceAccentColor(sourceTitle: String): Color {
    if (sourceTitle.isBlank()) return SourceAccentPalette[0]
    return SourceAccentPalette[abs(sourceTitle.hashCode()) % SourceAccentPalette.size]
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RssFeedScreen(
    modifier: Modifier = Modifier,
    viewModel: RssFeedViewModel = hiltViewModel(),
    digestViewModel: DailyDigestViewModel = hiltViewModel(),
    isActive: Boolean = true,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDigestSettings: () -> Unit = onOpenSettings,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val digestUiState by digestViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSearch by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showDailyDigest by remember { mutableStateOf(true) }

    LaunchedEffect(isActive, showDailyDigest) {
        if (!isActive) return@LaunchedEffect
        if (showDailyDigest) {
            digestViewModel.onOpened()
        } else {
            viewModel.onOpened()
        }
    }

    LaunchedEffect(digestUiState.errorMessage, digestUiState.statusMessage) {
        digestUiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            digestViewModel.clearMessages()
        }
        digestUiState.statusMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            digestViewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
        uiState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
        uiState.statusMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    BackHandler {
        when {
            uiState.previewArticle != null -> viewModel.dismissPreview()
            showSearch -> {
                showSearch = false
                viewModel.setSearchQuery("")
            }
            else -> onClose()
        }
    }

    val openInBrowser: (String) -> Unit = { url ->
        openExternalUrl(context, url)
    }

    val unreadVisibleCount = remember(uiState.visibleArticles, uiState.settings.readArticleIds) {
        uiState.visibleArticles.count { it.id !in uiState.settings.readArticleIds }
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RssCanvasColor)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .navigationBarsPadding(),
    ) {
        // Editorial top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp)) {
                Text(
                    text = "Feed",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
                val subtitle = buildFeedSubtitle(uiState)
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!showDailyDigest && uiState.settings.feeds.isNotEmpty()) {
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) viewModel.setSearchQuery("")
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = "Search articles",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (unreadVisibleCount > 0 && uiState.selectedFilterId != RSS_FILTER_BOOKMARKS) {
                    IconButton(
                        onClick = { viewModel.markAllVisibleRead() },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = "Mark all read",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { viewModel.refresh() },
                    enabled = !uiState.isRefreshing,
                    modifier = Modifier.size(38.dp),
                ) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh feeds",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add feed",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Manage RSS feeds",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = showSearch,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            RssPillSearchBar(
                query = uiState.searchQuery,
                onQueryChange = viewModel::setSearchQuery,
                onClear = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        viewModel.setSearchQuery("")
                    } else {
                        showSearch = false
                    }
                },
            )
        }

        // Source filter pills with Daily Digest + unread counts
        val enabledFeeds = remember(uiState.settings.feeds) {
            uiState.settings.feeds.filter { it.enabled }
        }
        val unreadBySource = remember(uiState.articles, uiState.settings.readArticleIds) {
            uiState.articles
                .filter { it.id !in uiState.settings.readArticleIds }
                .groupingBy { it.sourceId }
                .eachCount()
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "filter_digest") {
                RssPillChip(
                    label = "✦ Daily Digest",
                    selected = showDailyDigest,
                    onClick = {
                        showDailyDigest = !showDailyDigest
                        if (showDailyDigest) showSearch = false
                    },
                )
            }
            if (enabledFeeds.isNotEmpty() || uiState.settings.bookmarkedArticles.isNotEmpty()) {
                item(key = "filter_all") {
                    val totalUnread = uiState.unreadCount
                    RssPillChip(
                        label = if (totalUnread > 0) "All · $totalUnread" else "All",
                        selected = !showDailyDigest && uiState.selectedFilterId == null,
                        onClick = {
                            showDailyDigest = false
                            viewModel.selectFilter(null)
                        },
                    )
                }
                if (uiState.settings.bookmarkedArticles.isNotEmpty()) {
                    item(key = "filter_saved") {
                        RssPillChip(
                            label = "Saved · ${uiState.settings.bookmarkedArticles.size}",
                            selected = !showDailyDigest && uiState.selectedFilterId == RSS_FILTER_BOOKMARKS,
                            onClick = {
                                showDailyDigest = false
                                viewModel.selectFilter(RSS_FILTER_BOOKMARKS)
                            },
                        )
                    }
                }
                items(enabledFeeds, key = { it.id }) { feed ->
                    val count = unreadBySource[feed.id] ?: 0
                    RssPillChip(
                        label = if (count > 0) "${feed.title} · $count" else feed.title,
                        selected = !showDailyDigest && uiState.selectedFilterId == feed.id,
                        onClick = {
                            showDailyDigest = false
                            viewModel.selectFilter(
                                if (uiState.selectedFilterId == feed.id) null else feed.id
                            )
                        },
                    )
                }
                item(key = "filter_add") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RssCardSurface,
                        modifier = Modifier
                            .border(0.75.dp, RssCardBorder, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showAddDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add feed",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Main content
        if (showDailyDigest) {
            val bookmarkedIds = remember(uiState.settings.bookmarkedArticles) {
                uiState.settings.bookmarkedArticles.map { it.id }.toSet()
            }
            DailyDigestContent(
                uiState = digestUiState,
                showImages = uiState.settings.showImages,
                bookmarkedIds = bookmarkedIds,
                onRefresh = digestViewModel::refresh,
                onOpenCategoriesSettings = onOpenDigestSettings,
                onToggleBookmark = digestViewModel::toggleBookmark,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (uiState.settings.feeds.isEmpty()) {
            RssEmptyState(
                isAddingFeed = uiState.isAddingFeed,
                onAddFeedClick = { showAddDialog = true },
                onAddPreset = viewModel::addPreset,
                onOpenSettings = onOpenSettings,
            )
        } else {
            val articles = uiState.visibleArticles
            val bookmarkedIds = remember(uiState.settings.bookmarkedArticles) {
                uiState.settings.bookmarkedArticles.map { it.id }.toSet()
            }
            val showImages = uiState.settings.showImages
            val showHeroCard =
                showImages &&
                    uiState.searchQuery.isBlank() &&
                    articles.isNotEmpty() &&
                    articles.first().imageUrl.isNotBlank()

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (articles.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = RssCardSurface,
                                modifier = Modifier.size(60.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.RssFeed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text =
                                    when {
                                        uiState.isRefreshing -> "Fetching latest stories…"
                                        uiState.searchQuery.isNotBlank() -> "No matching stories"
                                        uiState.settings.hideReadArticles -> "You're all caught up"
                                        else -> "No stories yet — pull down to refresh"
                                    },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (showHeroCard) {
                            val hero = articles.first()
                            item(key = "hero_${hero.id}") {
                                RssHeroArticleCard(
                                    article = hero,
                                    isRead = hero.id in uiState.settings.readArticleIds,
                                    isBookmarked = hero.id in bookmarkedIds,
                                    showSummary = uiState.settings.showSummaries,
                                    onClick = { viewModel.onArticleTapped(hero, openInBrowser) },
                                    onToggleBookmark = { viewModel.toggleBookmark(hero) },
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        val listArticles = if (showHeroCard) articles.drop(1) else articles
                        items(listArticles, key = { it.id }) { article ->
                            val isRead = article.id in uiState.settings.readArticleIds
                            val isBookmarked = article.id in bookmarkedIds
                            RssArticleCard(
                                article = article,
                                isRead = isRead,
                                isBookmarked = isBookmarked,
                                showSummary = uiState.settings.showSummaries,
                                showImages = showImages,
                                onClick = { viewModel.onArticleTapped(article, openInBrowser) },
                                onToggleBookmark = { viewModel.toggleBookmark(article) },
                            )
                        }
                        item(key = "bottom_pad") {
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddRssFeedDialog(
            isLoading = uiState.isAddingFeed,
            onAdd = { url ->
                viewModel.addFeed(url)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    uiState.previewArticle?.let { article ->
        val isBookmarked = uiState.settings.bookmarkedArticles.any { it.id == article.id }
        RssArticlePreviewSheet(
            article = article,
            showImages = uiState.settings.showImages,
            isBookmarked = isBookmarked,
            onToggleBookmark = { viewModel.toggleBookmark(article) },
            onOpenInBrowser = {
                viewModel.dismissPreview()
                if (article.link.isNotBlank()) openInBrowser(article.link)
            },
            onCopyLink = { copyArticleLink(context, article.link) },
            onShare = { shareArticle(context, article) },
            onDismiss = viewModel::dismissPreview,
        )
    }
}

@Composable
private fun RssArticleImage(
    url: String,
    maxWidthPx: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = RssImageLoader.peekMemory(url, maxWidthPx),
        key1 = url,
        key2 = maxWidthPx,
    ) {
        if (value == null && url.isNotBlank()) {
            value = RssImageLoader.load(context, url, maxWidthPx)
        }
    }

    Box(modifier = modifier.background(Color(0xFF1A1A20))) {
        val bmp = imageBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun RssHeroArticleCard(
    article: RssArticle,
    isRead: Boolean,
    isBookmarked: Boolean,
    showSummary: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val accent = remember(article.sourceTitle) { sourceAccentColor(article.sourceTitle) }
    val rel = remember(article.publishedAtMillis) {
        if (article.publishedAtMillis > 0L) formatRelativeTime(article.publishedAtMillis) else ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(RssCardSurface)
            .border(0.75.dp, RssCardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .alpha(if (isRead) 0.6f else 1f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            RssArticleImage(
                url = article.imageUrl,
                maxWidthPx = 720,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.12f),
                            1.0f to RssCardSurface.copy(alpha = 0.96f),
                        ),
                    ),
            )
            // Floating source badge + bookmark button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = article.sourceTitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                ) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Save article",
                            tint = if (isBookmarked) accent else Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 15.dp, top = 2.dp)) {
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    letterSpacing = (-0.2).sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (showSummary && article.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val host = remember(article.link) { extractHost(article.link) }
                Text(
                    text = buildList {
                        if (rel.isNotEmpty()) add(rel)
                        if (host.isNotEmpty()) add(host)
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

@Composable
private fun RssArticleCard(
    article: RssArticle,
    isRead: Boolean,
    isBookmarked: Boolean,
    showSummary: Boolean,
    showImages: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val cardAlpha = if (isRead) 0.5f else 1f
    val accent = remember(article.sourceTitle) { sourceAccentColor(article.sourceTitle) }
    val hasImage = showImages && article.imageUrl.isNotBlank()
    val rel = remember(article.publishedAtMillis) {
        if (article.publishedAtMillis > 0L) formatRelativeTime(article.publishedAtMillis) else ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .alpha(cardAlpha),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isRead) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = article.sourceTitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (rel.isNotEmpty()) {
                            Text(
                                text = " · $rel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 21.sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showSummary && article.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = article.summary,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasImage) {
                    Spacer(Modifier.width(14.dp))
                    RssArticleImage(
                        url = article.imageUrl,
                        maxWidthPx = 320,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(92.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(0.5.dp, RssCardBorder, RoundedCornerShape(12.dp)),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val host = remember(article.link) { extractHost(article.link) }
                if (host.isNotEmpty()) {
                    Text(
                        text = host,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(11.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.size(26.dp),
                ) {
                    Icon(
                        imageVector =
                            if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isBookmarked) "Remove bookmark" else "Save article",
                        tint =
                            if (isBookmarked) accent
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = Color.White.copy(alpha = 0.08f),
        )
    }
}

@Composable
private fun RssPillSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = RssCardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(44.dp)
            .border(0.75.dp, RssCardBorder, RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search headlines or sources…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun RssPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor =
        if (selected) MaterialTheme.colorScheme.primary
        else RssCardSurface
    val textColor =
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (selected) Color.Transparent else RssCardBorder
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = Modifier
            .border(0.75.dp, borderColor, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun RssEmptyState(
    isAddingFeed: Boolean,
    onAddFeedClick: () -> Unit,
    onAddPreset: (RssPresetFeed) -> Unit,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RssCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, RssCardBorder, RoundedCornerShape(16.dp)),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.RssFeed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Curate your calm feed",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "No algorithms, just sources you choose.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Paste an RSS/Atom link or any website URL for automatic discovery, or pick a starter feed below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onAddFeedClick,
                            enabled = !isAddingFeed,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Feed URL")
                        }
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Import OPML")
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Suggested feeds",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        items(RssPresetFeeds.suggested, key = { it.url }) { preset ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RssCardSurface,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, RssCardBorder, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isAddingFeed) { onAddPreset(preset) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = preset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Subscribe",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddRssFeedDialog(
    isLoading: Boolean,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var urlInput by remember { mutableStateOf("") }
    FokusAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add RSS or Website URL",
                color = MaterialTheme.colorScheme.onBackground,
            )
        },
        text = {
            Column {
                Text(
                    text = "Supports RSS 2.0, Atom, and automatic feed discovery from website links.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("https://example.com/feed.xml") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            FokusTextButton(
                onClick = { onAdd(urlInput) },
                enabled = urlInput.isNotBlank() && !isLoading,
            ) {
                Text(if (isLoading) "Adding..." else "Add")
            }
        },
        dismissButton = {
            FokusTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RssArticlePreviewSheet(
    article: RssArticle,
    showImages: Boolean,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = remember(article.sourceTitle) { sourceAccentColor(article.sourceTitle) }
    val readMinutes = remember(article.summary) {
        val words = article.summary.split(Regex("\\s+")).count { it.isNotBlank() }
        if (words >= 40) "${(words / 180).coerceAtLeast(1)} min read" else ""
    }

    // Note: FokusBottomSheet already wraps its content in verticalScroll; do not nest another verticalScroll here.
    FokusBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
        ) {
            if (showImages && article.imageUrl.isNotBlank()) {
                RssArticleImage(
                    url = article.imageUrl,
                    maxWidthPx = 720,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(0.5.dp, RssCardBorder, RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.height(14.dp))
            }
            Text(
                text = buildList {
                    add(article.sourceTitle)
                    if (article.publishedAtMillis > 0L) add(formatRelativeTime(article.publishedAtMillis))
                    if (readMinutes.isNotEmpty()) add(readMinutes)
                }.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (article.author.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "By ${article.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text =
                    article.summary.ifBlank {
                        "No preview text provided by this feed. Open the article in your browser to read the full story."
                    },
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
            )
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (article.link.isNotBlank()) {
                    Button(
                        onClick = onOpenInBrowser,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Read article")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector =
                                if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Save",
                            tint = if (isBookmarked) accent else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (article.link.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        IconButton(onClick = onCopyLink) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy link",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share link",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildFeedSubtitle(uiState: RssFeedUiState): String {
    val feedsCount = uiState.settings.feeds.count { it.enabled }
    if (feedsCount == 0) return "Calm reader"
    val unread = uiState.unreadCount
    val updated = uiState.settings.lastRefreshMillis
    val parts = buildList {
        if (unread > 0) add("$unread unread") else add(if (feedsCount == 1) "1 feed" else "$feedsCount feeds")
        if (updated > 0L) add(formatRelativeTime(updated))
    }
    return parts.joinToString(" · ")
}

private fun formatRelativeTime(timestampMillis: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    if (mins < 1L) return "just now"
    if (mins < 60L) return "${mins}m"
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    if (hours < 24L) return "${hours}h"
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return "${days}d"
}

private fun extractHost(url: String): String {
    if (url.isBlank()) return ""
    return runCatching {
        URI(url.trim()).host.orEmpty().removePrefix("www.")
    }.getOrDefault("")
}

private fun copyArticleLink(context: Context, link: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Article URL", link))
    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
}

private fun openExternalUrl(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) {
        Toast.makeText(context, "Article has no link", Toast.LENGTH_SHORT).show()
        return
    }
    val normalized =
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, normalized.toUri()).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "No browser found for this link", Toast.LENGTH_SHORT).show()
    }
}

private fun shareArticle(context: Context, article: RssArticle) {
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, article.title)
            putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.link}")
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share article").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
