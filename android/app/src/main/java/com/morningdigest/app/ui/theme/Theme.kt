package com.morningdigest.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 朝らしい爽やかなスカイブルー×サンライズカラーパレット
private val LightColors = lightColorScheme(
    primary = Color(0xFF0284C7),          // 爽やかな朝空ブルー
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF0D9488),        // フレッシュなティール
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFFD97706),         // 朝陽のアンバー
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF3F8FC),       // 澄んだ朝のライトブルーグレー
    surface = Color.White,
    surfaceVariant = Color(0xFFEAF2F8),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF94A3B8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0B1520),
    surface = Color(0xFF132232),
    surfaceVariant = Color(0xFF1E3246),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF64748B)
)

data class CategoryColorStyle(
    val accent: Color,
    val badgeBg: Color,
    val badgeText: Color
)

object CategoryPalette {
    // ジャンル別テーマカラー
    fun forNews(categoryId: String, darkTheme: Boolean): CategoryColorStyle {
        return when (categoryId) {
            "domestic" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFF818CF8), Color(0xFF1E296B), Color(0xFFC7D2FE))
            } else {
                CategoryColorStyle(Color(0xFF283593), Color(0xFFE8EAF6), Color(0xFF1A237E)) // 国内：藍
            }
            "international" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFF2DD4BF), Color(0xFF0F4C46), Color(0xFFCCFBF1))
            } else {
                CategoryColorStyle(Color(0xFF00796B), Color(0xFFE0F2F1), Color(0xFF004D40)) // 国際：ティール
            }
            "sports" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFFFB923C), Color(0xFF6C2E06), Color(0xFFFFEDD5))
            } else {
                CategoryColorStyle(Color(0xFFEA580C), Color(0xFFFFF3E0), Color(0xFFBF360C)) // スポーツ：オレンジ
            }
            "economy" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFF4ADE80), Color(0xFF14532D), Color(0xFFDCFCE7))
            } else {
                CategoryColorStyle(Color(0xFF2E7D32), Color(0xFFE8F5E9), Color(0xFF1B5E20)) // 経済：緑
            }
            "ai" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFFC084FC), Color(0xFF4A1D6E), Color(0xFFF3E8FF))
            } else {
                CategoryColorStyle(Color(0xFF7B1FA2), Color(0xFFF3E5F5), Color(0xFF4A148C)) // AI：紫
            }
            "consulting" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFF60A5FA), Color(0xFF1E3A5F), Color(0xFFDBEAFE))
            } else {
                CategoryColorStyle(Color(0xFF0369A1), Color(0xFFE0F2FE), Color(0xFF0C4A6E)) // コンサル業界：ロイヤルシアン
            }
            "gadget" -> if (darkTheme) {
                CategoryColorStyle(Color(0xFFF472B6), Color(0xFF6D1742), Color(0xFFFCE7F3))
            } else {
                CategoryColorStyle(Color(0xFFDB2777), Color(0xFFFCE7F3), Color(0xFF9D174D)) // ガジェット：マゼンタピンク
            }
            else -> if (darkTheme) {
                CategoryColorStyle(Color(0xFF38BDF8), Color(0xFF0C4A6E), Color(0xFFE0F2FE))
            } else {
                CategoryColorStyle(Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF0369A1))
            }
        }
    }

    fun forNote(darkTheme: Boolean): CategoryColorStyle = if (darkTheme) {
        CategoryColorStyle(Color(0xFF34D399), Color(0xFF064E3B), Color(0xFFD1FAE5))
    } else {
        CategoryColorStyle(Color(0xFF059669), Color(0xFFD1FAE5), Color(0xFF065F46))
    }

    fun forTrend(darkTheme: Boolean): CategoryColorStyle = if (darkTheme) {
        CategoryColorStyle(Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFFEF3C7))
    } else {
        CategoryColorStyle(Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFF92400E))
    }
}

@Composable
fun MorningDigestTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
