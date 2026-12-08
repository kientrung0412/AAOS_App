package com.example.cardemo.feature.passenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.data.ux.UxRestrictionsRepository
import com.example.cardemo.feature.media.MediaViewModel
import com.example.cardemo.feature.media.NowPlayingCard
import com.example.cardemo.ui.components.LocalUxState
import com.example.cardemo.ui.theme.CarDemoTheme
import com.example.cardemo.ui.theme.CarDimens
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Activity chạy trên màn hình hành khách / màn hình hàng ghế sau.
 * Dùng lại MediaViewModel (MVI): cùng MediaSession với màn hình trung tâm.
 * Muốn âm thanh phát riêng cho ghế này, app phải chạy dưới user được gán cho occupant zone đó.
 */
@AndroidEntryPoint
class PassengerActivity : ComponentActivity() {

    @Inject lateinit var uxRestrictions: UxRestrictionsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val displayId = display?.displayId ?: -1
        setContent {
            CarDemoTheme {
                // registerListener() mặc định trả hạn chế của màn hình chính -> áp dụng cả ở đây là phía an toàn.
                val ux by uxRestrictions.state.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalUxState provides ux) {
                    val mediaViewModel: MediaViewModel = hiltViewModel()
                    val media by mediaViewModel.state.collectAsStateWithLifecycle()
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.safeDrawingPadding().padding(CarDimens.ScreenPadding), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Màn hình hành khách", style = MaterialTheme.typography.headlineMedium)
                            Text("Display ID: $displayId")
                            NowPlayingCard(media.player, mediaViewModel::onIntent)
                        }
                    }
                }
            }
        }
    }
}
