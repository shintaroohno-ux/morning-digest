package com.morningdigest.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DailyDigest(
    val date: String = "",
    @SerialName("generated_at") val generatedAt: String = "",
    val briefing: String = "",
    @SerialName("news_categories") val newsCategories: List<NewsCategory> = emptyList(),
    @SerialName("note_picks") val notePicks: List<NotePick> = emptyList(),
    @SerialName("google_trends") val googleTrends: List<TrendItem> = emptyList()
)

@Serializable
data class NewsCategory(
    val id: String,
    val label: String,
    val items: List<NewsItem> = emptyList()
)

@Serializable
data class NewsItem(
    val title: String,
    val source: String = "",
    val summary: String = "",
    val url: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("image_url") val imageUrl: String = ""
)

@Serializable
data class NotePick(
    @SerialName("category_id") val categoryId: String,
    @SerialName("category_label") val categoryLabel: String,
    val title: String,
    val author: String = "",
    val summary: String = "",
    val url: String = "",
    @SerialName("image_url") val imageUrl: String = ""
)

@Serializable
data class TrendItem(
    val rank: Int,
    val keyword: String,
    val traffic: String = "",
    val description: String = "",
    val url: String = "",
    @SerialName("image_url") val imageUrl: String = ""
)
