package com.morningdigest.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.morningdigest.app.data.DailyDigest
import com.morningdigest.app.data.DigestRepository
import com.morningdigest.app.data.DigestSource
import com.morningdigest.app.worker.DigestNotifier
import com.morningdigest.app.worker.DigestScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DigestTab(val id: String, val label: String) {
    ALL("all", "すべて"),
    DOMESTIC("domestic", "国内"),
    INTERNATIONAL("international", "国際"),
    SPORTS("sports", "スポーツ"),
    ECONOMY("economy", "経済"),
    AI("ai", "AI"),
    CONSULTING("consulting", "コンサル業界"),
    GADGET("gadget", "ガジェット"),
    NOTE("note", "note"),
    TRENDS("trends", "トレンド"),
    BOOKMARKS("bookmarks", "保存済み")
}

data class DigestUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val showUnreadOnly: Boolean = false,
    val digest: DailyDigest = DailyDigest(),
    val source: DigestSource = DigestSource.SAMPLE,
    val warning: String? = null,
    val selectedTab: DigestTab = DigestTab.ALL,
    val bookmarkedUrls: Set<String> = emptySet(),
    val readUrls: Set<String> = emptySet(),
    val feedUrl: String = "",
    val notifyHour: Int = DigestRepository.DEFAULT_NOTIFY_HOUR,
    val notifyMinute: Int = DigestRepository.DEFAULT_NOTIFY_MINUTE
)

class DigestViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DigestRepository(application)

    private val _uiState = MutableStateFlow(
        DigestUiState(
            bookmarkedUrls = repository.getBookmarkedUrls(),
            readUrls = repository.getReadUrls(),
            feedUrl = repository.getFeedUrl(),
            notifyHour = repository.getNotifyHour(),
            notifyMinute = repository.getNotifyMinute()
        )
    )
    val uiState: StateFlow<DigestUiState> = _uiState.asStateFlow()

    init {
        refresh(forceRemote = false, isUserPull = false)
    }

    fun selectTab(tab: DigestTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun toggleUnreadOnly() {
        _uiState.update { it.copy(showUnreadOnly = !it.showUnreadOnly) }
    }

    fun refresh(forceRemote: Boolean = true, isUserPull: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isUserPull) it.copy(isRefreshing = true)
                else it.copy(isLoading = it.digest.date.isBlank(), isRefreshing = it.digest.date.isNotBlank())
            }
            val result = repository.loadDigest(forceRemote = forceRemote)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    digest = result.digest,
                    source = result.source,
                    warning = result.warning
                )
            }
        }
    }

    fun toggleBookmark(url: String) {
        if (url.isBlank()) return
        val updated = repository.toggleBookmark(url)
        _uiState.update { it.copy(bookmarkedUrls = updated) }
    }

    fun markAsRead(url: String) {
        if (url.isBlank()) return
        val updated = repository.markAsRead(url)
        _uiState.update { it.copy(readUrls = updated) }
    }

    fun toggleRead(url: String) {
        if (url.isBlank()) return
        val updated = repository.toggleRead(url)
        _uiState.update { it.copy(readUrls = updated) }
    }

    fun saveSettings(feedUrl: String, hour: Int, minute: Int) {
        repository.setFeedUrl(feedUrl)
        repository.setNotifyTime(hour, minute)
        DigestScheduler.scheduleDaily(getApplication(), hour, minute)
        _uiState.update {
            it.copy(
                feedUrl = repository.getFeedUrl(),
                notifyHour = repository.getNotifyHour(),
                notifyMinute = repository.getNotifyMinute()
            )
        }
        refresh(forceRemote = true, isUserPull = true)
    }

    fun sendTestNotification() {
        val digest = _uiState.value.digest
        DigestNotifier.showMorningNotification(
            context = getApplication(),
            title = "☀️ ${digest.date.ifBlank { "今朝" }} の朝刊ダイジェスト（テスト）",
            body = digest.briefing.ifBlank { "毎朝6時の配信テスト通知です。" }
        )
    }
}
