package com.example.cardemo.feature.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.data.media.MediaClientState
import com.example.cardemo.ui.components.BigButton
import com.example.cardemo.ui.components.LocalUxState
import com.example.cardemo.ui.components.MonoText
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard
import com.example.cardemo.ui.components.TouchButton
import com.example.cardemo.ui.components.limitForUx

@Composable
fun MediaRoute(viewModel: MediaViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MediaScreen(state, viewModel::onIntent)
}

@Composable
fun MediaScreen(state: MediaState, onIntent: (MediaIntent) -> Unit) {
    val ux = LocalUxState.current
    ScreenColumn {
        item { NowPlayingCard(state.player, onIntent) }
        item {
            SectionCard(
                "Audio focus",
                subtitle = "Bấm Phát rồi bấm nút dưới: nhạc bị duck (giảm âm lượng) trong lúc đọc chỉ dẫn",
            ) {
                BigButton("Giả lập chỉ dẫn dẫn đường", onClick = { onIntent(MediaIntent.SimulateNavigationPrompt) })
                state.focusLog.limitForUx(ux).forEach { MonoText(it) }
            }
        }
        item {
            val library = state.player.library
            val shown = library.limitForUx(ux)
            SectionCard(
                "Thư viện (MediaBrowser.onLoadChildren)",
                subtitle = "${library.size} bài · hiển thị ${shown.size} (LIMIT_CONTENT khi lái)",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    shown.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${item.title} · ${item.subtitle}", Modifier.weight(1f))
                            TouchButton("▶", { onIntent(MediaIntent.PlayItem(item.id)) })
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Audio zones", subtitle = "Âm thanh riêng cho từng vị trí ghế") {
                Text("Thiết bị output của user / audio zone hiện tại:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.outputDevices.forEach { MonoText(it) }
                Text(
                    "CarAudioService định tuyến: UID → user → occupant zone → audio zone; trong zone: " +
                        "AudioAttributes.usage → volume group → BUS. App chỉ cần đặt usage đúng và chạy dưới user của ghế.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun NowPlayingCard(player: MediaClientState, onIntent: (MediaIntent) -> Unit) {
    SectionCard(
        title = "Đang phát",
        subtitle = if (player.connected) "MediaController ↔ MediaSession (DemoMediaService)" else "Đang kết nối MediaBrowser…",
    ) {
        Text(player.title, style = MaterialTheme.typography.headlineSmall)
        Text(player.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TouchButton("⏮", { onIntent(MediaIntent.Previous) }, player.connected)
            BigButton(
                if (player.isPlaying) "Tạm dừng" else "Phát",
                onClick = { onIntent(MediaIntent.PlayPause) },
                enabled = player.connected,
            )
            TouchButton("⏭", { onIntent(MediaIntent.Next) }, player.connected)
        }
    }
}
