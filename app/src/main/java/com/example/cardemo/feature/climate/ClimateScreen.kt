package com.example.cardemo.feature.climate

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.ui.components.MessageBanner
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard
import com.example.cardemo.ui.components.ToggleRow
import com.example.cardemo.ui.components.TouchButton

@Composable
fun ClimateRoute(viewModel: ClimateViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ClimateScreen(state, viewModel::onIntent)
}

@Composable
fun ClimateScreen(state: ClimateState, onIntent: (ClimateIntent) -> Unit) {
    ScreenColumn {
        state.message?.let { message ->
            item { MessageBanner(message, onDismiss = { onIntent(ClimateIntent.DismissMessage) }) }
        }
        item {
            SectionCard("Điều hoà", subtitle = "HVAC_* · area = vùng ghế") {
                ToggleRow("Nguồn điều hoà", state.hvacPowerOn, { onIntent(ClimateIntent.SetHvacPower(it)) })
                if (state.hvacZones.isEmpty()) {
                    Text("Không đọc được nhiệt độ điều hoà (thiếu quyền CONTROL_CAR_CLIMATE?)", color = MaterialTheme.colorScheme.error)
                }
                state.hvacZones.forEach { zone ->
                    Stepper(
                        label = zone.label,
                        value = zone.temperatureC?.let { "%.1f °C".format(it) } ?: "–",
                        enabled = zone.temperatureC != null,
                        onMinus = { onIntent(ClimateIntent.AdjustTemperature(zone.areaId, -STEP_C)) },
                        onPlus = { onIntent(ClimateIntent.AdjustTemperature(zone.areaId, +STEP_C)) },
                    )
                }
                Stepper(
                    label = "Quạt",
                    value = state.fanSpeed?.toString() ?: "–",
                    enabled = state.fanSpeed != null,
                    onMinus = { onIntent(ClimateIntent.AdjustFan(-1)) },
                    onPlus = { onIntent(ClimateIntent.AdjustFan(+1)) },
                )
            }
        }
        item {
            SectionCard("Đèn") {
                ToggleRow(
                    label = "Đèn pha",
                    checked = state.headlightsOn,
                    onCheckedChange = { onIntent(ClimateIntent.SetHeadlights(it)) },
                    enabled = !state.headlightsOn || state.canTurnOffHeadlights,
                    supportingText = if (state.headlightsOn && !state.canTurnOffHeadlights) "Chỉ tắt được khi xe đứng yên" else null,
                )
            }
        }
        item {
            SectionCard("Khoá cửa", subtitle = "DOOR_LOCK · area = cửa") {
                if (state.doors.isEmpty()) {
                    Text("Không đọc được khoá cửa (thiếu quyền CONTROL_CAR_DOORS?)", color = MaterialTheme.colorScheme.error)
                }
                state.doors.forEach { door ->
                    ToggleRow(
                        label = door.label,
                        checked = door.locked,
                        onCheckedChange = { onIntent(ClimateIntent.SetDoorLock(door.areaId, it)) },
                        enabled = !door.locked || state.canUnlockDoors,
                        supportingText = when {
                            !door.locked -> "Đang mở"
                            state.canUnlockDoors -> "Đã khoá"
                            else -> "Đã khoá · chỉ mở được khi xe đứng yên"
                        },
                    )
                }
            }
        }
    }
}

private const val STEP_C = 0.5f

@Composable
private fun Stepper(label: String, value: String, enabled: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TouchButton("−", onMinus, enabled)
        Text(value, Modifier.width(160.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
        TouchButton("+", onPlus, enabled)
    }
}
