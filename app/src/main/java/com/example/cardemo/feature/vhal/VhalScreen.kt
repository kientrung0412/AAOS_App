package com.example.cardemo.feature.vhal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.data.vehicle.PropertyConfigInfo
import com.example.cardemo.data.vehicle.VhalAreas
import com.example.cardemo.data.vehicle.VhalPropertyId
import com.example.cardemo.ui.components.DriveSafeTextField
import com.example.cardemo.ui.components.InfoRow
import com.example.cardemo.ui.components.MonoText
import com.example.cardemo.ui.components.ParkedOnly
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard
import com.example.cardemo.ui.theme.CarDimens

@Composable
fun VhalRoute(viewModel: VhalViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ParkedOnly { VhalScreen(state, viewModel::onIntent) }
}

@Composable
fun VhalScreen(state: VhalState, onIntent: (VhalIntent) -> Unit) {
    val shown = state.visible
    ScreenColumn {
        item {
            SectionCard("Vehicle Property ID", subtitle = "Mỗi tín hiệu của xe là một property 32-bit trong VHAL") {
                MonoText(
                    """
                    PERF_VEHICLE_SPEED = 0x1 1 60 0207
                                         │ │ │  └ index
                                         │ │ └─── kiểu giá trị: FLOAT
                                         │ └───── area: GLOBAL (1 giá trị cho cả xe)
                                         └─────── group: SYSTEM (chuẩn AOSP; 2 = VENDOR của OEM)
                    HVAC_TEMPERATURE_SET = 0x15600503 -> area SEAT: mỗi vùng ghế một giá trị
                    DOOR_LOCK            = 0x16200B02 -> area DOOR, kiểu BOOLEAN
                    """.trimIndent(),
                )
            }
        }
        item {
            DriveSafeTextField(state.query, { onIntent(VhalIntent.QueryChanged(it)) }, "Lọc theo tên hoặc 0x…")
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${state.configs.size} property app được phép thấy · hiển thị ${shown.size}",
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onIntent(VhalIntent.Reload) }, Modifier.heightIn(min = CarDimens.TouchTarget)) { Text("Tải lại") }
            }
        }
        items(shown, key = { it.propertyId }) { config ->
            PropertyCard(config, state, onIntent)
        }
    }
}

@Composable
private fun PropertyCard(config: PropertyConfigInfo, state: VhalState, onIntent: (VhalIntent) -> Unit) {
    val expanded = state.expandedId == config.propertyId
    Card(Modifier.fillMaxWidth().clickable { onIntent(VhalIntent.ToggleExpanded(config.propertyId)) }) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.heightIn(min = CarDimens.TouchTarget), verticalAlignment = Alignment.CenterVertically) {
                Text(config.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                MonoText(VhalPropertyId.hex(config.propertyId))
            }
            if (!expanded) return@Column
            val parts = VhalPropertyId.decode(config.propertyId)
            InfoRow("Group / Area type / Value type", "${parts.group} / ${parts.area} / ${parts.type}")
            InfoRow("Kiểu Java", config.valueType)
            InfoRow("Quyền truy cập", VhalPropertyId.accessLabel(config.access))
            InfoRow("Change mode", VhalPropertyId.changeModeLabel(config.changeMode))
            if (config.changeMode == 2) {
                InfoRow("Sample rate", "%.1f – %.1f Hz".format(config.minSampleRate, config.maxSampleRate))
            }
            Text("Area IDs:", color = MaterialTheme.colorScheme.onSurfaceVariant)
            config.areaIds.forEach { area ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("0x%X · %s".format(area, VhalAreas.label(config.propertyId, area)), Modifier.weight(1f))
                    Text(state.values[AreaKey(config.propertyId, area)].orEmpty())
                    if (config.access != 2 /* WRITE-only */) {
                        TextButton(
                            onClick = { onIntent(VhalIntent.ReadValue(config.propertyId, area)) },
                            Modifier.heightIn(min = CarDimens.TouchTarget),
                        ) { Text("Đọc") }
                    }
                }
            }
        }
    }
}
