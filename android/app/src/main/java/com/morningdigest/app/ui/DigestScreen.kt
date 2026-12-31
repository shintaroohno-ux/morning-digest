package com.morningdigest.app.ui

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morningdigest.app.data.NewsCategory
import com.morningdigest.app.data.NewsItem
import com.morningdigest.app.data.NotePick
import com.morningdigest.app.data.TrendItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigestScreen(viewModel: DigestViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Morning Digest",
                            style = MaterialTheme.typography.titleLarge,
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
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh(forceRemote = true) }) {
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
                    Tab(
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (uiState.selectedTab == tab) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                DigestContentList(
                    uiState = uiState,
                    onOpenUrl = { url -> openInCustomTab(context, url) },
                    onToggleBookmark = { url -> viewModel.toggleBookmark(url) }
                )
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
    onOpenUrl: (String) -> Unit,
    onToggleBookmark: (String) -> Unit
) {
    val digest = uiState.digest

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
                    item { BriefingCard(digest.briefing) }
                }

                if (digest.googleTrends.isNotEmpty()) {
                    item { SectionHeader("Google トレンド（日本）") }
                    items(digest.googleTrends.take(5)) { trend ->
                        TrendCard(trend = trend, onClick = { onOpenUrl(resolveTrendUrl(trend)) })
                    }
                }

                if (digest.notePicks.isNotEmpty()) {
                    item { SectionHeader("今日の note おすすめ（3選）") }
                    items(digest.notePicks) { pick ->
                        NotePickCard(
                            pick = pick,
                            isBookmarked = uiState.bookmarkedUrls.contains(pick.url),
                            onToggleBookmark = { onToggleBookmark(pick.url) },
                            onClick = { onOpenUrl(pick.url) }
                        )
                    }
                }

                digest.newsCategories.forEach { category ->
                    if (category.items.isNotEmpty()) {
                        item { SectionHeader("ニュース：${category.label}") }
                        items(category.items) { article ->
                            NewsArticleCard(
                                categoryLabel = category.label,
                                item = article,
                                isBookmarked = uiState.bookmarkedUrls.contains(article.url),
                                onToggleBookmark = { onToggleBookmark(article.url) },
                                onClick = { onOpenUrl(article.url) }
                            )
                        }
                    }
                }
            }

            DigestTab.NOTE -> {
                item { SectionHeader("note ピックアップ（学び・AI活用・人気記事）") }
                if (digest.notePicks.isEmpty()) {
                    item { EmptyStateText("今日の note ピックアップはありません。") }
                } else {
                    items(digest.notePicks) { pick ->
                        NotePickCard(
                            pick = pick,
                            isBookmarked = uiState.bookmarkedUrls.contains(pick.url),
                            onToggleBookmark = { onToggleBookmark(pick.url) },
                            onClick = { onOpenUrl(pick.url) }
                        )
                    }
                }
            }

            DigestTab.TRENDS -> {
                item { SectionHeader("Google トレンド（日本）") }
                if (digest.googleTrends.isEmpty()) {
                    item { EmptyStateText("トレンドデータがありません。") }
                } else {
                    items(digest.googleTrends) { trend ->
                        TrendCard(trend = trend, onClick = { onOpenUrl(resolveTrendUrl(trend)) })
                    }
                }
            }

            DigestTab.BOOKMARKS -> {
                item { SectionHeader("保存済み記事") }
                val savedNews = digest.newsCategories.flatMap { cat ->
                    cat.items.filter { uiState.bookmarkedUrls.contains(it.url) }.map { cat.label to it }
                }
                val savedNotes = digest.notePicks.filter { uiState.bookmarkedUrls.contains(it.url) }

                if (savedNews.isEmpty() && savedNotes.isEmpty()) {
                    item { EmptyStateText("ブックマークした記事がここに表示されます。") }
                } else {
                    items(savedNotes) { pick ->
                        NotePickCard(
                            pick = pick,
                            isBookmarked = true,
                            onToggleBookmark = { onToggleBookmark(pick.url) },
                            onClick = { onOpenUrl(pick.url) }
                        )
                    }
                    items(savedNews) { (label, article) ->
                        NewsArticleCard(
                            categoryLabel = label,
                            item = article,
                            isBookmarked = true,
                            onToggleBookmark = { onToggleBookmark(article.url) },
                            onClick = { onOpenUrl(article.url) }
                        )
                    }
                }
            }

            else -> {
                val category: NewsCategory? = digest.newsCategories.find { it.id == uiState.selectedTab.id }
                item { SectionHeader("ニュース：${uiState.selectedTab.label}") }
                if (category == null || category.items.isEmpty()) {
                    item { EmptyStateText("このジャンルの記事はまだありません。") }
                } else {
                    items(category.items) { article ->
                        NewsArticleCard(
                            categoryLabel = category.label,
                            item = article,
                            isBookmarked = uiState.bookmarkedUrls.contains(article.url),
                            onToggleBookmark = { onToggleBookmark(article.url) },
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
private fun BriefingCard(briefing: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.WbSunny,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "今朝のブリーフィング",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = briefing,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun NewsArticleCard(
    categoryLabel: String,
    item: NewsItem,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "保存",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (item.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NotePickCard(
    pick: NotePick,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "note • ${pick.categoryLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "保存",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pick.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (pick.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pick.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrendCard(
    trend: TrendItem,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#${trend.rank}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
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
                                    Icons.Default.TrendingUp,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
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

private fun openInCustomTab(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val customTabsIntent = CustomTabsIntent.Builder().build()
        customTabsIntent.launchUrl(context, Uri.parse(url))
    }
}
