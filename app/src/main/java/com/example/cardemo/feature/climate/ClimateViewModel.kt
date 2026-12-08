package com.example.cardemo.feature.climate

import androidx.lifecycle.viewModelScope
import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.vehicle.VehicleRepository
import com.example.cardemo.data.vehicle.VhalAreas
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HvacZoneUi(val areaId: Int, val label: String, val temperatureC: Float?)
data class DoorUi(val areaId: Int, val label: String, val locked: Boolean)

data class ClimateState(
    val hvacZones: List<HvacZoneUi> = emptyList(),
    val minC: Float = 16f,
    val maxC: Float = 28f,
    val hvacPowerOn: Boolean = false,
    val fanSpeed: Int? = null,
    val fanMin: Int = 0,
    val fanMax: Int = 6,
    val headlightsOn: Boolean = false,
    val doors: List<DoorUi> = emptyList(),
    /** false khi đang chạy hoặc chưa rõ tốc độ */
    val isStationary: Boolean = false,
    /** Lỗi gần nhất, giữ tới khi người dùng đóng */
    val message: String? = null,
) : UiState {
    /** Tắt đèn pha / mở khoá cửa chỉ khi xe đứng yên – UI khoá trước, repository kiểm tra lại. */
    val canTurnOffHeadlights: Boolean get() = isStationary
    val canUnlockDoors: Boolean get() = isStationary
}

sealed interface ClimateIntent : UiIntent {
    data class AdjustTemperature(val areaId: Int, val deltaC: Float) : ClimateIntent
    data class SetHvacPower(val on: Boolean) : ClimateIntent
    data class AdjustFan(val delta: Int) : ClimateIntent
    data class SetHeadlights(val on: Boolean) : ClimateIntent
    data class SetDoorLock(val areaId: Int, val locked: Boolean) : ClimateIntent
    data object DismissMessage : ClimateIntent
}

@HiltViewModel
class ClimateViewModel @Inject constructor(
    private val vehicle: VehicleRepository,
) : MviViewModel<ClimateState, ClimateIntent, Nothing>(ClimateState()) {

    init {
        vehicle.state.reduceInto { s ->
            copy(
                hvacZones = s.hvac.areaIds.map { HvacZoneUi(it, VhalAreas.seatLabel(it), s.hvacTempsC[it]) },
                minC = s.hvac.minC,
                maxC = s.hvac.maxC,
                hvacPowerOn = s.hvacPowerOn == true,
                fanSpeed = s.fanSpeed,
                fanMin = s.hvac.fanMin,
                fanMax = s.hvac.fanMax,
                headlightsOn = (s.headlightsState ?: 0) != 0,
                doors = s.doorAreaIds.map { DoorUi(it, VhalAreas.doorLabel(it), s.doorLocked[it] == true) },
                isStationary = s.isStationary,
            )
        }
    }

    override fun onIntent(intent: ClimateIntent) {
        when (intent) {
            is ClimateIntent.AdjustTemperature -> {
                val zone = currentState.hvacZones.firstOrNull { it.areaId == intent.areaId } ?: return
                val current = zone.temperatureC ?: return // chưa biết giá trị hiện tại thì không đoán
                val target = (current + intent.deltaC).coerceIn(currentState.minC, currentState.maxC)
                write { vehicle.setHvacTemperature(intent.areaId, target) }
            }
            is ClimateIntent.SetHvacPower -> write { vehicle.setHvacPower(intent.on) }
            is ClimateIntent.AdjustFan -> {
                val current = currentState.fanSpeed ?: return
                val target = (current + intent.delta).coerceIn(currentState.fanMin, currentState.fanMax)
                write { vehicle.setFanSpeed(target) }
            }
            is ClimateIntent.SetHeadlights -> write { vehicle.setHeadlights(intent.on) }
            is ClimateIntent.SetDoorLock -> write { vehicle.setDoorLock(intent.areaId, intent.locked) }
            ClimateIntent.DismissMessage -> setState { copy(message = null) }
        }
    }

    /** Không cập nhật State lạc quan: State chỉ đổi khi VHAL gửi event xác nhận. */
    private fun write(block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            block().onFailure { e -> setState { copy(message = e.message ?: "Không thực hiện được lệnh") } }
        }
    }
}
