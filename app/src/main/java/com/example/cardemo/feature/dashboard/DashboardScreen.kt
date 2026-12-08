package com.example.cardemo.feature.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.ui.components.BigButton
import com.example.cardemo.ui.components.InfoRow
import com.example.cardemo.ui.components.LocalUxState
import com.example.cardemo.ui.components.MonoText
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard

@Composable
fun DashboardRoute(viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DashboardScreen(state, viewModel::onIntent)
}

@Composable
fun DashboardScreen(state: DashboardState, onIntent: (DashboardIntent) -> Unit) {
    val ux = LocalUxState.current
    ScreenColumn {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionCard("Tốc độ", Modifier.weight(1f), subtitle = "PERF_VEHICLE_SPEED · CONTINUOUS") {
                    SpeedGauge(state.speedKmh)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionCard("Xe", subtitle = "INFO_* · GEAR_SELECTION · PARKING_BRAKE_ON") {
                        InfoRow("Hãng", state.make)
                        InfoRow("Cần số", state.gear)
                        InfoRow("Phanh tay", state.parkingBrake)
                        InfoRow("Nhiệt độ ngoài trời", state.outsideTemp)
                        InfoRow("Đèn pha", state.headlights)
                    }
                    SectionCard("Pin", subtitle = "EV_BATTERY_LEVEL / INFO_EV_BATTERY_CAPACITY") {
                        Text(state.batteryPercent?.let { "%.1f %%".format(it) } ?: "–", style = MaterialTheme.typography.headlineMedium)
                        LinearProgressIndicator(
                            progress = { (state.batteryPercent ?: 0f) / 100f },
                            modifier = Modifier.fillMaxWidth().height(12.dp),
                        )
                        Text(
                            "%.1f / %.1f kWh".format(state.batteryKwh, state.capacityKwh),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        // Nhật ký VHAL là thông tin kỹ thuật, không cần cho việc lái -> chỉ hiện khi xe đỗ (ISO 15005 / 16673)
        if (!ux.requiresDistractionOptimization) {
            item {
                SectionCard(
                    "Nhật ký VHAL",
                    subtitle = "→ set (app gửi) · ← event (CarPropertyEventCallback) · ✓/✗ subscribe",
                ) {
                    BigButton("Subscribe lại", onClick = { onIntent(DashboardIntent.Resubscribe) })
                    state.vhalLog.forEach { MonoText(it) }
                }
            }
        }
    }
}

@Composable
private fun SpeedGauge(speedKmh: Float, maxKmh: Float = 200f) {
    val track = MaterialTheme.colorScheme.surface
    val progress = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth().aspectRatio(1.3f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val stroke = 28.dp.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 150f, 240f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                progress, 150f, 240f * (speedKmh / maxKmh).coerceIn(0f, 1f), false,
                topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%.0f".format(speedKmh), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
            Text("km/h", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
