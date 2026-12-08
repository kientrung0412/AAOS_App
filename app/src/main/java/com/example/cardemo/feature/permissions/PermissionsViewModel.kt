package com.example.cardemo.feature.permissions

import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiEffect
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.permission.PermissionItem
import com.example.cardemo.data.permission.PermissionRepository
import com.example.cardemo.data.vehicle.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class PermissionsState(
    val signing: List<Pair<String, String>> = emptyList(),
    val items: List<PermissionItem> = emptyList(),
) : UiState {
    /** Quyền dangerous chưa cấp -> xin được bằng hộp thoại */
    val requestable: List<String> get() = items.filter { it.isRuntime && !it.granted }.map { it.name }
}

sealed interface PermissionsIntent : UiIntent {
    /** Màn hình được mở lại (có thể vừa cấp quyền bằng adb / Settings). */
    data object Refresh : PermissionsIntent
    data object RequestRuntimePermissions : PermissionsIntent
    data class PermissionsResult(val results: Map<String, Boolean>) : PermissionsIntent
}

sealed interface PermissionsEffect : UiEffect {
    /** Xin quyền cần Activity -> để UI xử lý. */
    data class LaunchPermissionRequest(val permissions: List<String>) : PermissionsEffect
}

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val permissions: PermissionRepository,
    private val vehicle: VehicleRepository,
) : MviViewModel<PermissionsState, PermissionsIntent, PermissionsEffect>(PermissionsState()) {

    init {
        reload()
    }

    override fun onIntent(intent: PermissionsIntent) {
        when (intent) {
            PermissionsIntent.Refresh -> reload()
            PermissionsIntent.RequestRuntimePermissions -> {
                val names = currentState.requestable
                if (names.isNotEmpty()) sendEffect(PermissionsEffect.LaunchPermissionRequest(names))
            }
            is PermissionsIntent.PermissionsResult -> {
                reload()
                // getCarPropertyConfig() giờ có thể trả config -> subscribe lại
                if (intent.results.values.any { it }) vehicle.resubscribe()
            }
        }
    }

    private fun reload() = setState { copy(signing = permissions.signingInfo(), items = permissions.permissions()) }
}
