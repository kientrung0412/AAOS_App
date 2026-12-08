package com.example.cardemo.feature.main

import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.ux.UxRestrictionsRepository
import com.example.cardemo.data.ux.UxState
import com.example.cardemo.data.vehicle.VehicleGear
import com.example.cardemo.data.vehicle.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

enum class Destination(val label: String) {
    DASHBOARD("Xe"),
    CLIMATE("Điều hoà"),
    VHAL("VHAL"),
    UX("UX"),
    PERMISSIONS("Quyền"),
    DISPLAYS("Màn hình"),
    MEDIA("Media"),
}

data class MainState(
    val destination: Destination = Destination.DASHBOARD,
    val carConnected: Boolean = false,
    val speedKmh: Float = 0f,
    val gearLabel: String = "–",
    val ux: UxState = UxState.Unknown,
) : UiState

sealed interface MainIntent : UiIntent {
    data class Navigate(val destination: Destination) : MainIntent
}


@HiltViewModel
class MainViewModel @Inject constructor(
    vehicle: VehicleRepository,
    uxRestrictions: UxRestrictionsRepository,
) : MviViewModel<MainState, MainIntent, Nothing>(MainState()) {

    init {
        vehicle.state.reduceInto { s ->
            copy(carConnected = s.connected, speedKmh = s.speedKmh ?: 0f, gearLabel = VehicleGear.label(s.gear))
        }
        uxRestrictions.state.reduceInto { copy(ux = it) }
    }

    override fun onIntent(intent: MainIntent) {
        when (intent) {
            is MainIntent.Navigate -> setState { copy(destination = intent.destination) }
        }
    }
}
