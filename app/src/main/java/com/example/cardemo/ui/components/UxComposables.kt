package com.example.cardemo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cardemo.data.ux.UxState
import com.example.cardemo.ui.theme.CarDimens

/**
 * UxState của màn hình hiện tại, cấp từ MainViewModel (hoặc PassengerActivity).
 * Mọi composable có thể tự hạn chế mà không cần ViewModel riêng biết về UX.
 */
val LocalUxState = compositionLocalOf { UxState.Unknown }

/** LIMIT_CONTENT: cắt danh sách theo maxCumulativeContentItems. */
fun <T> List<T>.limitForUx(ux: UxState): List<T> =
    if (ux.limitContent) take(ux.maxCumulativeContentItems.coerceAtLeast(0)) else this

/** LIMIT_STRING_LENGTH: cắt chuỗi theo maxRestrictedStringLength. */
fun String.limitForUx(ux: UxState): String =
    if (ux.limitStringLength && length > ux.maxStringLength) take((ux.maxStringLength - 1).coerceAtLeast(0)) + "…" else this

/** Ô nhập liệu tự khoá khi có NO_KEYBOARD, đồng thời ẩn bàn phím đang mở. */
@Composable
fun DriveSafeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val ux = LocalUxState.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(ux.noKeyboard) {
        if (ux.noKeyboard) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = CarDimens.TouchTarget),
        enabled = !ux.noKeyboard,
        singleLine = true,
        label = { Text(label) },
        supportingText = if (ux.noKeyboard) {
            { Text("Bàn phím bị tắt khi xe đang chạy (UX_RESTRICTIONS_NO_KEYBOARD)") }
        } else {
            null
        },
    )
}

/**
 * NO_SETUP: màn hình cấu hình / công cụ kỹ thuật (quyền, VHAL inspector, đa màn hình) chỉ dùng khi xe đỗ.
 * Nội dung bị ẩn nhưng State vẫn giữ trong ViewModel -> dừng xe là tiếp tục được (ISO 15005: có thể gián đoạn và tiếp tục).
 */
@Composable
fun ParkedOnly(content: @Composable () -> Unit) {
    if (LocalUxState.current.noSetup) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Default.Warning, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.tertiary)
            Text(
                "Chỉ dùng được khi xe đã đỗ",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        content()
    }
}

/** NO_VIDEO: không render nội dung video (composable bị dispose -> video dừng). */
@Composable
fun VideoGate(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val ux = LocalUxState.current
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (ux.noVideo) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Warning, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
                Text(
                    "Video tạm dừng khi xe đang chạy\n(UX_RESTRICTIONS_NO_VIDEO)",
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            content()
        }
    }
}
