package com.example.cardemo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Kích thước tối thiểu cho màn hình trong xe:
 * - Vùng chạm ≥ 76 dp (Android Automotive design guidelines) – thao tác chính xác khi xe rung.
 * - Chữ ≥ 24 sp: ở khoảng cách nhìn ~70 cm cho chiều cao ký tự ≥ 20 arcmin theo ISO 15008.
 */
object CarDimens {
    val TouchTarget = 76.dp
    val ScreenPadding = 24.dp
    val Spacing = 16.dp
}

/*
 * Màu: tương phản chữ/nền ≥ 4.5:1 cho mọi cặp on*/* (ISO 15008 yêu cầu tối thiểu 3:1).
 * Có cả giao diện ngày và đêm: AAOS đổi uiMode theo property NIGHT_MODE của VHAL,
 * isSystemInDarkTheme() đọc lại uiMode đó nên giao diện tự đổi theo điều kiện ánh sáng.
 */
private val NightColors = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00141F),
    secondary = Color(0xFF81C784),
    onSecondary = Color(0xFF00210B),
    tertiary = Color(0xFFFFB74D),
    onTertiary = Color(0xFF2B1700),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFECEFF1),
    surface = Color(0xFF151A21),
    onSurface = Color(0xFFECEFF1),
    surfaceVariant = Color(0xFF1E252E),
    onSurfaceVariant = Color(0xFFB0BEC5),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2D0000),
    errorContainer = Color(0xFF5C1111),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val DayColors = lightColorScheme(
    primary = Color(0xFF01579B),
    onPrimary = Color.White,
    secondary = Color(0xFF1B5E20),
    onSecondary = Color.White,
    tertiary = Color(0xFF8A4B00),
    onTertiary = Color.White,
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF0E1116),
    surface = Color.White,
    onSurface = Color(0xFF0E1116),
    surfaceVariant = Color(0xFFE3E8EE),
    onSurfaceVariant = Color(0xFF37474F),
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val base = Typography()

/** Không cỡ chữ nào dưới 24 sp. */
private val CarTypography = Typography(
    displayLarge = base.displayLarge.copy(fontSize = 96.sp, lineHeight = 104.sp),
    headlineMedium = base.headlineMedium.copy(fontSize = 40.sp, lineHeight = 48.sp),
    headlineSmall = base.headlineSmall.copy(fontSize = 36.sp, lineHeight = 44.sp),
    titleLarge = base.titleLarge.copy(fontSize = 32.sp, lineHeight = 40.sp),
    titleMedium = base.titleMedium.copy(fontSize = 28.sp, lineHeight = 36.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 28.sp, lineHeight = 36.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 26.sp, lineHeight = 34.sp),
    bodySmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp),
    labelLarge = base.labelLarge.copy(fontSize = 24.sp, lineHeight = 32.sp),
    labelMedium = base.labelMedium.copy(fontSize = 24.sp, lineHeight = 32.sp),
    labelSmall = base.labelSmall.copy(fontSize = 24.sp, lineHeight = 32.sp),
)

@Composable
fun CarDemoTheme(night: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (night) NightColors else DayColors,
        typography = CarTypography,
        content = content,
    )
}
