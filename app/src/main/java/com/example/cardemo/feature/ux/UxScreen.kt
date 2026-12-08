package com.example.cardemo.feature.ux

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.data.ux.UxState
import com.example.cardemo.ui.components.DriveSafeTextField
import com.example.cardemo.ui.components.InfoRow
import com.example.cardemo.ui.components.MonoText
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard
import com.example.cardemo.ui.components.VideoGate
import com.example.cardemo.ui.components.limitForUx

private const val LONG_TEXT =
    "Tin nhắn dài: Chiều nay họp lúc 3 giờ tại văn phòng tầng 12, nhớ mang theo bản kế hoạch quý " +
        "và số liệu bán hàng tháng trước, sau đó cả nhóm sẽ đi ăn tối ở nhà hàng gần đó."

@Composable
fun UxRoute(viewModel: UxViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    UxRestrictionsScreen(state, viewModel::onIntent)
}

@Composable
fun UxRestrictionsScreen(state: UxScreenState, onIntent: (UxIntent) -> Unit) {
    val ux = state.ux

    ScreenColumn {
        item {
            SectionCard(
                "Trạng thái CarUxRestrictions",
                subtitle = if (ux.known) "CarUxRestrictionsManager" else "Chưa kết nối → mặc định hạn chế tối đa (fail-safe)",
            ) {
                InfoRow("requiresDistractionOptimization", ux.requiresDistractionOptimization.toString())
                InfoRow("activeRestrictions", "0x%03X".format(ux.activeRestrictions))
                UxState.FLAGS.forEach { (flag, name) ->
                    val on = ux.has(flag)
                    Row {
                        Text(name, Modifier.weight(1f))
                        Text(
                            if (on) "BẬT" else "tắt",
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            color = if (on) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (ux.requiresDistractionOptimization) {
                    HorizontalDivider()
                    InfoRow("maxCumulativeContentItems", ux.maxCumulativeContentItems.toString())
                    InfoRow("maxRestrictedStringLength", ux.maxStringLength.toString())
                    InfoRow("maxContentDepth", ux.maxContentDepth.toString())
                }
            }
        }
        item {
            SectionCard("1 · Không cho gõ phím", subtitle = "NO_KEYBOARD → ô nhập bị khoá, bàn phím đang mở bị ẩn") {
                DriveSafeTextField(state.destinationQuery, { onIntent(UxIntent.DestinationQueryChanged(it)) }, "Tìm điểm đến")
            }
        }
        item {
            val all = state.sampleItems
            val shown = all.limitForUx(ux)
            SectionCard("2 · Giới hạn độ dài danh sách", subtitle = "LIMIT_CONTENT → tối đa maxCumulativeContentItems mục") {
                shown.forEach { Text("• $it") }
                if (shown.size < all.size) {
                    Text("Đã ẩn ${all.size - shown.size} mục. Dừng xe để xem toàn bộ.", color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        item {
            SectionCard("3 · Giới hạn độ dài chuỗi", subtitle = "LIMIT_STRING_LENGTH → cắt theo maxRestrictedStringLength") {
                Text(LONG_TEXT.limitForUx(ux))
            }
        }
        item {
            SectionCard("4 · Không phát video", subtitle = "NO_VIDEO → ngừng render video, chỉ giữ âm thanh nếu có") {
                VideoGate { FakeVideo() }
            }
        }
        item {
            SectionCard("Khai báo trong AndroidManifest") {
                MonoText(
                    """
                    <activity android:name=".ui.MainActivity">
                        <meta-data android:name="distractionOptimized"
                                   android:value="true"/>
                    </activity>
                    """.trimIndent(),
                )
                Text(
                    "Activity không khai báo sẽ bị hệ thống che bằng ActivityBlockingActivity khi xe chạy. " +
                        "Khai báo rồi thì app PHẢI tự tuân thủ các cờ ở trên – hãng xe sẽ kiểm tra khi duyệt app.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "Video" giả: gradient chuyển động. Bị dispose khi NO_VIDEO -> animation dừng. */
@Composable
private fun FakeVideo() {
    val t by rememberInfiniteTransition(label = "video").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2500, easing = LinearEasing), RepeatMode.Reverse),
        label = "phase",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.linearGradient(
                listOf(Color(0xFF0D47A1), Color(0xFF00BCD4), Color(0xFFFFC107)),
                start = Offset(size.width * t, 0f),
                end = Offset(size.width * (1 - t), size.height),
            ),
        )
        drawCircle(Color.White.copy(alpha = 0.8f), radius = size.minDimension / 10, center = Offset(size.width * t, size.height / 2))
    }
}
