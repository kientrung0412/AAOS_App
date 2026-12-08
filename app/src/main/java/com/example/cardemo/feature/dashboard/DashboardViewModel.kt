package com.example.cardemo.feature.dashboard

import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.vehicle.VehicleGear
import com.example.cardemo.data.vehicle.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class DashboardState(
    val speedKmh: Float = 0f,
    val make: String = "–",
    val gear: String = "–",
    val parkingBrake: String = "–",
    val outsideTemp: String = "–",
    val headlights: String = "–",
    val batteryPercent: Float? = null,
    val batteryKwh: Float = 0f,
    val capacityKwh: Float = 0f,
    val vhalLog: List<String> = emptyList(),
) : UiState

sealed interface DashboardIntent : UiIntent {
    data object Resubscribe : DashboardIntent
}


@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val vehicle: VehicleRepository,
) : MviViewModel<DashboardState, DashboardIntent, Nothing>(DashboardState()) {

    init {
        vehicle.state.reduceInto { s ->
            copy(
                speedKmh = s.speedKmh ?: 0f,
                make = s.make ?: "–",
                gear = VehicleGear.label(s.gear),
                parkingBrake = s.parkingBrakeOn?.let { if (it) "Kéo" else "Nhả" } ?: "–",
                outsideTemp = s.outsideTempC?.let { "%.1f °C".format(it) } ?: "–",
                headlights = when (s.headlightsState) {
                    null -> "–"
                    0 -> "Tắt"
                    1 -> "Bật"
                    2 -> "Ban ngày"
                    else -> "?"
                },
                batteryPercent = s.batteryPercent,
                batteryKwh = (s.batteryLevelWh ?: 0f) / 1000f,
                capacityKwh = (s.batteryCapacityWh ?: 0f) / 1000f,
            )
        }
        vehicle.log.reduceInto { copy(vhalLog = it) }
    }

    override fun onIntent(intent: DashboardIntent) {
        when (intent) {
            DashboardIntent.Resubscribe -> vehicle.resubscribe()
        }
    }
}
