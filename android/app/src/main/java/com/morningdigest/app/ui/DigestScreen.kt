package com.morningdigest.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.morningdigest.app.data.NewsCategory
import com.morningdigest.app.data.NewsItem
import com.morningdigest.app.data.NotePick
import com.morningdigest.app.data.TrendItem
import com.morningdigest.app.ui.theme.CategoryColorStyle
import com.morningdigest.app.ui.theme.CategoryPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigestScreen(viewModel: DigestViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    var showSettings by remember { mutableStateOf(false) }

    val allUrls = remember(uiState.digest) {
        buildList {
            uiState.digest.newsCategories.forEach { cat ->
                cat.items.forEach { if (it.url.isNotBlank()) add(it.url) }
            }
            uiState.digest.notePicks.forEach { if (it.url.isNotBlank()) add(it.url) }
            uiState.digest.googleTrends.forEach { add(resolveTrendUrl(it)) }
        }.distinct()
    }
    val unreadCount = allUrls.count { !uiState.readUrls.contains(it) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF0284C7), Color(0xFF38BDF8))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WbSunny,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Morning Digest",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (uiState.digest.date.isNotBlank()) {
                                Text(
                                    text = "${uiState.digest.date}  •  毎朝 %02d:%02d 配信".format(
                                        uiState.notifyHour,
                                        uiState.notifyMinute
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh(forceRemote = true, isUserPull = true) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "更新")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "設定")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val tabs = DigestTab.entries
            ScrollableTabRow(
                selectedTabIndex = tabs.indexOf(uiState.selectedTab),
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEach { tab ->
                    val tabColor = when (tab) {
                        DigestTab.DOMESTIC,
                        DigestTab.INTERNATIONAL,
                        DigestTab.SPORTS,
                        DigestTab.ECONOMY,
                        DigestTab.AI,
                        DigestTab.CONSULTING,
                        DigestTab.GADGET -> CategoryPalette.forNews(tab.id, darkTheme).accent
                        DigestTab.NOTE -> CategoryPalette.forNote(darkTheme).accent
                        DigestTab.TRENDS -> CategoryPalette.forTrend(darkTheme).accent
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val selected = uiState.selectedTab == tab
                    Tab(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (tab != DigestTab.ALL && tab != DigestTab.BOOKMARKS) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) tabColor else tabColor.copy(alpha = 0.55f))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = tab.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) tabColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                }
            }

            // 未読カウント & 「未読だけ表示」切り替えバー
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "未読 $unreadCount / ${allUrls.size} 件",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "未読だけ表示",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.showUnreadOnly,
                            onCheckedChange = { viewModel.toggleUnreadOnly() }
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = { viewModel.refresh(forceRemote = true, isUserPull = true) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    DigestContentList(
                        uiState = uiState,
                        darkTheme = darkTheme,
                        onOpenUrl = { url ->
                            viewModel.markAsRead(url)
                            openInCustomTab(context, url)
                        },
                        onOpenXSearch = { query -> openXSearch(context, query) },
                        onToggleBookmark = { url -> viewModel.toggleBookmark(url) },
                        onToggleRead = { url -> viewModel.toggleRead(url) }
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            initialUrl = uiState.feedUrl,
            initialHour = uiState.notifyHour,
            initialMinute = uiState.notifyMinute,
            onDismiss = { showSettings = false },
            onSave = { url, hour, minute ->
                viewModel.saveSettings(url, hour, minute)
                showSettings = false
            },
            onSendTestNotification = { viewModel.sendTestNotification() }
        )
    }
}

@Composable
private fun DigestContentList(
    uiState: DigestUiState,
    darkTheme: Boolean,
    onOpenUrl: (String) -> Unit,
    onOpenXSearch: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleRead: (String) -> Unit
) {
    val digest = uiState.digest
    val unreadOnly = uiState.showUnreadOnly

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!uiState.warning.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        when (uiState.selectedTab) {
            DigestTab.ALL -> {
                if (digest.briefing.isNotBlank()) {
                    item { BriefingCard(digest.briefing, darkTheme) }
                }

                val trends = digest.googleTrends.take(5).filter { trend ->
                    !unreadOnly || !uiState.readUrls.contains(resolveTrendUrl(trend))
                }
                if (trends.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Google トレンド（日本）",
                            accentColor = CategoryPalette.forTrend(darkTheme).accent
                        )
                    }
                    items(trends) { trend ->
                        val trendUrl = resolveTrendUrl(trend)
                        TrendCard(
                            trend = trend,
                            style = CategoryPalette.forTrend(darkTheme),
                            isRead = uiState.readUrls.contains(trendUrl),
                            onToggleRead = { onToggleRead(trendUrl) },
                            onOpenX = { onOpenXSearch(trend.keyword) },
                            onClick = { onOpenUrl(trendUrl) }
                        )
                    }
                }

                val notes = digest.notePicks.filter { pick ->
                    !unreadOnly || !uiState.readUrls.contains(pick.url)
                }
                if (notes.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "今日の note おすすめ（4選）",
                            accentColor = CategoryPalette.forNote(darkTheme).accent
                        )
                    }
                    items(notes) { pick ->
                        NotePickCard(
                            pick = pick,
                            style = CategoryPalette.forNote(darkTheme),
                            isBookmarked = uiState.bookmarkedUrls.contains(pick.url),
                            isRead = uiState.readUrls.contains(pick.url),
                            onToggleBookmark = { onToggleBookmark(pick.url) },
                            onToggleRead = { onToggleRead(pick.url) },
                            onClick = { onOpenUrl(pick.url) }
                        )
                    }
                }

                digest.newsCategories.forEach { category ->
                    val filteredItems = category.items.filter { item ->
                        !unreadOnly || !uiState.readUrls.contains(item.url)
                    }
                    if (filteredItems.isNotEmpty()) {
                        val catStyle = CategoryPalette.forNews(category.id, darkTheme)
                        item {
                            SectionHeader(
                                title = "ニュース：${category.label}",
                                accentColor = catStyle.accent
                            )
                        }
                        items(filteredItems) { article ->
                            NewsArticleCard(
                                categoryLabel = category.label,
                                style = catStyle,
                                item = article,
                                isBookmarked = uiState.bookmarkedUrls.contains(article.url),
                                isRead = uiState.readUrls.contains(article.url),
                                onToggleBookmark = { onToggleBookmark(article.url) },
                                onToggleRead = { onToggleRead(article.url) },
                                onOpenX = { onOpenXSearch(buildXSearchQuery(article.title)) },
                                onClick = { onOpenUrl(article.url) }
                            )
                        }
                    }
                }

                val hasAnyVisible = trends.isNotEmpty() || notes.isNotEmpty() ||
                    digest.newsCategories.any { cat -> cat.items.any { !unreadOnly || !uiState.readUrls.contains(it.url) } }
                if (!hasAnyVisible && unreadOnly) {
                    item { EmptyStateText("🎉 すべての記事を読み終えました！") }
                }
            }

            DigestTab.NOTE -> {
                val noteStyle = CategoryPalette.forNote(darkTheme)
                item {
                    SectionHeader(
                        title = "note ピックアップ（学び・AI活用・ガジェット・人気記事）",
                        accentColor = noteStyle.accent
                    )
                }
                val notes = digest.notePicks.filter { !unreadOnly || !uiState.readUrls.contains(it.url) }
                if (notes.isEmpty()) {
                    item {
                        EmptyStateText(
                            if (unreadOnly && digest.notePicks.isNotEmpty()) "未読の note 記事はありません。"
                            else "今日の note ピックアップはありません。"
                        )
                    }
                } else {
                    items(notes) { pick ->
                        NotePickCard(
                            pick = pick,
                            style = noteStyle,
                            isBookmarked = uiState.bookmarkedUrls.contains(pick.url),
                            isRead = uiState.readUrls.contains(pick.url),
                            onToggleBookmark = { onToggleBookmark(pick.url) },
                            onToggleRead = { onToggleRead(pick.url) },
                            onClick = { onOpenUrl(pick.url) }
                        )
                    }
                }
            }

            DigestTab.TRENDS -> {
                val trendStyle = CategoryPalette.forTrend(darkTheme)
                item {
                    SectionHeader(
                        title = "Google トレンド（日本）",
                        accentColor = trendStyle.accent
                    )
                }
                val trends = digest.googleTrends.filter { !unreadOnly || !uiState.readUrls.contains(resolveTrendUrl(it)) }
                if (trends.isEmpty()) {
                    item {
                        EmptyStateText(
                            if (unreadOnly && digest.googleTrends.isNotEmpty()) "未読のトレンドはありません。"
                            else "トレンドデータがありません。"
                        )
                    }
                } else {
                    items(trends) { trend ->
                        val trendUrl = resolveTrendUrl(trend)
                        TrendCard(
                            trend = trend,
                            style = trendStyle,
                            isRead = uiState.readUrls.contains(trendUrl),
                            onToggleRead = { onToggleRead(trendUrl) },
                            onOpenX = { onOpenXSearch(trend.keyword) },
                            onClick = { onOpenUrl(trendUrl) }
                        )
                    }
                }
            }

            DigestTab.BOOKMARKS -> {
                item {
                    SectionHeader(
                        title = "保存済み記事",
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                }
                val savedNews = digest.newsCategories.flatMap { cat ->
                    cat.items.filter {
                        uiState.bookmarkedUrls.contains(it.url) &&
                            (!unreadOnly || !uiState.readUrls.contains(it.url))
                    }.map { cat to it }
                }
                val savedNotes = digest.notePicks.filter {
                    uiState.bookmarkedUrls.contains(it.url) &&
                        (!unreadOnly || !uiState.readUrls.contains(it.url))
                }

                if (savedNews.isEmpty() && savedNotes.isEmpty()) {
                    item { EmptyStateText("ブックマークした記事がここに表示されます。") }
                } else {
                    items(savedNotes) { pick ->
                        NotePickCard(
                            pick = pick,
                            style = CategoryPalette.forNote(darkTheme),
                            isBookmarked = true,
                            isRead = uiState.readUrls.contains(pick.url),
                            onToggleBookmark = { onToggleBookmark(pick.url) },
                            onToggleRead = { onToggleRead(pick.url) },
                            onClick = { onOpenUrl(pick.url) }
                        )
                    }
                    items(savedNews) { (cat, article) ->
                        NewsArticleCard(
                            categoryLabel = cat.label,
                            style = CategoryPalette.forNews(cat.id, darkTheme),
                            item = article,
                            isBookmarked = true,
                            isRead = uiState.readUrls.contains(article.url),
                            onToggleBookmark = { onToggleBookmark(article.url) },
                            onToggleRead = { onToggleRead(article.url) },
                            onOpenX = { onOpenXSearch(buildXSearchQuery(article.title)) },
                            onClick = { onOpenUrl(article.url) }
                        )
                    }
                }
            }

            else -> {
                val category: NewsCategory? = digest.newsCategories.find { it.id == uiState.selectedTab.id }
                val catStyle = CategoryPalette.forNews(uiState.selectedTab.id, darkTheme)
                item {
                    SectionHeader(
                        title = "ニュース：${uiState.selectedTab.label}",
                        accentColor = catStyle.accent
                    )
                }
                val items = category?.items?.filter { !unreadOnly || !uiState.readUrls.contains(it.url) }.orEmpty()
                if (items.isEmpty()) {
                    item {
                        EmptyStateText(
                            if (unreadOnly && !category?.items.isNullOrEmpty()) "このジャンルの未読記事はありません。"
                            else "このジャンルの記事はまだありません。"
                        )
                    }
                } else {
                    items(items) { article ->
                        NewsArticleCard(
                            categoryLabel = uiState.selectedTab.label,
                            style = catStyle,
                            item = article,
                            isBookmarked = uiState.bookmarkedUrls.contains(article.url),
                            isRead = uiState.readUrls.contains(article.url),
                            onToggleBookmark = { onToggleBookmark(article.url) },
                            onToggleRead = { onToggleRead(article.url) },
                            onOpenX = { onOpenXSearch(buildXSearchQuery(article.title)) },
                            onClick = { onOpenUrl(article.url) }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun BriefingCard(briefing: String, darkTheme: Boolean) {
    val gradient = if (darkTheme) {
        Brush.linearGradient(colors = listOf(Color(0xFF0C4A6E), Color(0xFF155E75)))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFF0284C7), Color(0xFF38BDF8)))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFFFDE68A),
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "今朝のブリーフィング",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = briefing,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.95f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, accentColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun NewsArticleCard(
    categoryLabel: String,
    style: CategoryColorStyle,
    item: NewsItem,
    isBookmarked: Boolean,
    isRead: Boolean,
    onToggleBookmark: () -> Unit,
    onToggleRead: () -> Unit,
    onOpenX: () -> Unit,
    onClick: () -> Unit
) {
    val containerColor = if (isRead) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentAlpha = if (isRead) 0.50f else 1f
    val barColor = if (isRead) MaterialTheme.colorScheme.outline.copy(alpha = 0.4f) else style.accent

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isRead) 0.dp else 2.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(barColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(contentAlpha)
                    ) {
                        Surface(
                            color = if (isRead) MaterialTheme.colorScheme.surfaceVariant else style.badgeBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isRead) "$categoryLabel • 既読" else categoryLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else style.badgeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (item.source.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.source,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleRead,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isRead) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isRead) "未読に戻す" else "既読にする",
                                tint = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
                            )
                        }
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "保存",
                                tint = if (isBookmarked) style.accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(contentAlpha)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (item.imageUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.width(12.dp))
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .alpha(contentAlpha)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    XReactionsChip(onClick = onOpenX)
                }
            }
        }
    }
}

@Composable
private fun NotePickCard(
    pick: NotePick,
    style: CategoryColorStyle,
    isBookmarked: Boolean,
    isRead: Boolean,
    onToggleBookmark: () -> Unit,
    onToggleRead: () -> Unit,
    onClick: () -> Unit
) {
    val containerColor = if (isRead) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentAlpha = if (isRead) 0.50f else 1f
    val barColor = if (isRead) MaterialTheme.colorScheme.outline.copy(alpha = 0.4f) else style.accent

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isRead) 0.dp else 2.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(barColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(contentAlpha)
                    ) {
                        Surface(
                            color = if (isRead) MaterialTheme.colorScheme.surfaceVariant else style.badgeBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isRead) "note • ${pick.categoryLabel} • 既読" else "note • ${pick.categoryLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else style.badgeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (pick.author.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pick.author,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleRead,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isRead) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isRead) "未読に戻す" else "既読にする",
                                tint = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
                            )
                        }
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "保存",
                                tint = if (isBookmarked) style.accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(contentAlpha)
                    ) {
                        Text(
                            text = pick.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (pick.summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = pick.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pick.imageUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.width(12.dp))
                        AsyncImage(
                            model = pick.imageUrl,
                            contentDescription = pick.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .alpha(contentAlpha)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendCard(
    trend: TrendItem,
    style: CategoryColorStyle,
    isRead: Boolean,
    onToggleRead: () -> Unit,
    onOpenX: () -> Unit,
    onClick: () -> Unit
) {
    val containerColor = if (isRead) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentAlpha = if (isRead) 0.50f else 1f
    val barColor = if (isRead) MaterialTheme.colorScheme.outline.copy(alpha = 0.4f) else style.accent

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isRead) 0.dp else 2.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(barColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isRead) MaterialTheme.colorScheme.surfaceVariant else style.badgeBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .size(36.dp)
                        .alpha(contentAlpha)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#${trend.rank}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else style.badgeText
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = trend.keyword,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (trend.traffic.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AssistChip(
                                onClick = onClick,
                                label = { Text(trend.traffic, style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.height(26.dp)
                            )
                        }
                    }
                    if (trend.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = trend.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    XReactionsChip(onClick = onOpenX)
                }
                if (trend.imageUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    AsyncImage(
                        model = trend.imageUrl,
                        contentDescription = trend.keyword,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .alpha(contentAlpha)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
                IconButton(
                    onClick = onToggleRead,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isRead) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = if (isRead) "未読に戻す" else "既読にする",
                        tint = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

@Composable
private fun XReactionsChip(onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "𝕏 の反応を見る",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun EmptyStateText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 24.dp)
    )
}

@Composable
private fun SettingsDialog(
    initialUrl: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int) -> Unit,
    onSendTestNotification: () -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var hourText by remember { mutableStateOf(initialHour.toString()) }
    var minuteText by remember { mutableStateOf("%02d".format(initialMinute)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("配信設定") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("ダイジェスト JSON URL") },
                    placeholder = { Text("https://<user>.github.io/<repo>/daily_digest.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("通知 時 (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("分 (0-59)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("今すぐテスト通知を送る")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val h = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 6
                    val m = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    onSave(url, h, m)
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        }
    )
}

private fun resolveTrendUrl(trend: TrendItem): String {
    val raw = trend.url.trim()
    return if (raw.isBlank() || (raw.contains("trends.google") && raw.contains("/rss"))) {
        "https://www.google.com/search?q=${Uri.encode(trend.keyword)}"
    } else {
        raw
    }
}

private fun buildXSearchQuery(title: String): String {
    val cleaned = title
        .replace(Regex("【[^】]*】"), " ")
        .replace(Regex("\\[[^\\]]*]"), " ")
        .replace(Regex("[「」『』()（）]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    val primary = cleaned
        .split(Regex("[、。・|｜/／\\-－—]"))
        .firstOrNull { it.trim().length >= 4 }
        ?.trim()
        ?: cleaned
    return primary.take(24).trim().ifBlank { title.take(20) }
}

private fun openXSearch(context: Context, query: String) {
    if (query.isBlank()) return
    val url = "https://x.com/search?q=${Uri.encode(query)}&f=top"
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        openInCustomTab(context, url)
    }
}

private fun openInCustomTab(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val customTabsIntent = CustomTabsIntent.Builder().build()
        customTabsIntent.launchUrl(context, Uri.parse(url))
    }
}
