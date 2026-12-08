package com.example.cardemo.feature.displays

import android.app.ActivityOptions
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.feature.passenger.PassengerActivity
import com.example.cardemo.ui.components.InfoRow
import com.example.cardemo.ui.components.MessageBanner
import com.example.cardemo.ui.components.ParkedOnly
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard
import com.example.cardemo.ui.mvi.CollectEffects
import com.example.cardemo.ui.theme.CarDimens

@Composable
fun DisplaysRoute(viewModel: DisplaysViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is DisplaysEffect.LaunchPassengerUi -> {
                val options = ActivityOptions.makeBasic().setLaunchDisplayId(effect.displayId)
                val intent = Intent(context, PassengerActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                try {
                    context.startActivity(intent, options.toBundle())
                } catch (e: SecurityException) {
                    viewModel.onIntent(DisplaysIntent.LaunchFailed(effect.displayId, e.message ?: "SecurityException"))
                }
            }
        }
    }
    ParkedOnly { DisplaysScreen(state, viewModel::onIntent) }
}

@Composable
fun DisplaysScreen(state: DisplaysState, onIntent: (DisplaysIntent) -> Unit) {
    ScreenColumn {
        state.message?.let { message ->
            item { MessageBanner(message, onDismiss = { onIntent(DisplaysIntent.DismissMessage) }) }
        }
        item {
            SectionCard("Màn hình (DisplayManager)", subtitle = "Màn hình trung tâm, cụm đồng hồ, màn hình hành khách, màn hình sau…") {
                state.displays.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("#${d.id} · ${d.name}" + (if (d.isDefault) " (chính)" else ""), fontWeight = FontWeight.SemiBold)
                            Text("${d.size} · ${d.densityDpi} dpi · flags: ${d.flags}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(
                            onClick = { onIntent(DisplaysIntent.OpenPassengerUi(d.id)) },
                            modifier = Modifier.heightIn(min = CarDimens.TouchTarget),
                        ) {
                            Text("Mở UI hành khách")
                        }
                    }
                }
            }
        }
        item {
            SectionCard(
                "Occupant zones (CarOccupantZoneManager)",
                subtitle = "Mỗi chỗ ngồi = 1 zone, gắn với các display của ghế đó",
            ) {
                if (state.zones.isEmpty()) Text("Đang tải…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.zones.forEach { z ->
                    Text("Zone ${z.zoneId} · ${z.occupant} · ${z.seat}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "displays=${z.displayIds}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SectionCard("Người dùng (UserManager)") {
                state.userInfo.forEach { (k, v) -> InfoRow(k, v) }
                HorizontalDivider()
                Text(
                    "AAOS chạy ở chế độ headless system user: user 0 chỉ chạy dịch vụ nền, tài xế dùng user 10, 11… " +
                        "Từ Android 14 (MUMD) hành khách có thể đăng nhập user riêng trên màn hình của mình cùng lúc " +
                        "với tài xế (visible background user). Mỗi user có dữ liệu app riêng, nên app phải lưu cài đặt " +
                        "theo user và không giả định chỉ có một màn hình.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
