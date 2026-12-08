package com.example.cardemo.feature.vhal

import androidx.lifecycle.viewModelScope
import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.vehicle.PropertyConfigInfo
import com.example.cardemo.data.vehicle.VehicleRepository
import com.example.cardemo.data.vehicle.VhalPropertyId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AreaKey(val propertyId: Int, val areaId: Int)

data class VhalState(
    val configs: List<PropertyConfigInfo> = emptyList(),
    val query: String = "",
    val expandedId: Int? = null,
    val values: Map<AreaKey, String> = emptyMap(),
) : UiState {
    val visible: List<PropertyConfigInfo>
        get() = if (query.isBlank()) configs else configs.filter {
            it.name.contains(query, ignoreCase = true) ||
                VhalPropertyId.hex(it.propertyId).contains(query, ignoreCase = true)
        }
}

sealed interface VhalIntent : UiIntent {
    data class QueryChanged(val query: String) : VhalIntent
    data class ToggleExpanded(val propertyId: Int) : VhalIntent
    data class ReadValue(val propertyId: Int, val areaId: Int) : VhalIntent
    data object Reload : VhalIntent
}


@HiltViewModel
class VhalViewModel @Inject constructor(
    private val vehicle: VehicleRepository,
) : MviViewModel<VhalState, VhalIntent, Nothing>(VhalState()) {

    init {
        // Tải lại danh sách mỗi khi (re)connect CarService
        viewModelScope.launch {
            vehicle.state.map { it.connected }.distinctUntilChanged().collect { connected ->
                if (connected) loadConfigs() else setState { copy(configs = emptyList()) }
            }
        }
    }

    override fun onIntent(intent: VhalIntent) {
        when (intent) {
            is VhalIntent.QueryChanged -> setState { copy(query = intent.query) }
            is VhalIntent.ToggleExpanded -> setState {
                copy(expandedId = if (expandedId == intent.propertyId) null else intent.propertyId)
            }
            is VhalIntent.ReadValue -> viewModelScope.launch {
                val text = vehicle.readValue(intent.propertyId, intent.areaId)
                    .getOrElse { "Lỗi: ${it.javaClass.simpleName}" }
                setState { copy(values = values + (AreaKey(intent.propertyId, intent.areaId) to text)) }
            }
            VhalIntent.Reload -> viewModelScope.launch { loadConfigs() }
        }
    }

    private suspend fun loadConfigs() {
        val configs = vehicle.propertyConfigs()
        setState { copy(configs = configs) }
    }
}
