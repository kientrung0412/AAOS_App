package com.example.cardemo.feature.displays

import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiEffect
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.display.DisplayEntry
import com.example.cardemo.data.display.DisplayRepository
import com.example.cardemo.data.display.OccupantZoneEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class DisplaysState(
    val displays: List<DisplayEntry> = emptyList(),
    val zones: List<OccupantZoneEntry> = emptyList(),
    val userInfo: List<Pair<String, String>> = emptyList(),
    val message: String? = null,
) : UiState

sealed interface DisplaysIntent : UiIntent {
    data class OpenPassengerUi(val displayId: Int) : DisplaysIntent
    data class LaunchFailed(val displayId: Int, val reason: String) : DisplaysIntent
    data object DismissMessage : DisplaysIntent
}

sealed interface DisplaysEffect : UiEffect {
    /** startActivity cần Activity + ActivityOptions -> UI thực hiện. */
    data class LaunchPassengerUi(val displayId: Int) : DisplaysEffect
}

@HiltViewModel
class DisplaysViewModel @Inject constructor(
    repository: DisplayRepository,
) : MviViewModel<DisplaysState, DisplaysIntent, DisplaysEffect>(DisplaysState(userInfo = repository.userInfo())) {

    init {
        repository.displays.reduceInto { copy(displays = it) }
        repository.occupantZones.reduceInto { copy(zones = it) }
    }

    override fun onIntent(intent: DisplaysIntent) {
        when (intent) {
            is DisplaysIntent.OpenPassengerUi -> sendEffect(DisplaysEffect.LaunchPassengerUi(intent.displayId))
            is DisplaysIntent.LaunchFailed -> setState {
                copy(message = "Không mở được trên display ${intent.displayId}: ${intent.reason}")
            }
            DisplaysIntent.DismissMessage -> setState { copy(message = null) }
        }
    }
}
