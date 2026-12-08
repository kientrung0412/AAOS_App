package com.example.cardemo.feature.ux

import com.example.cardemo.core.mvi.MviViewModel
import com.example.cardemo.core.mvi.UiIntent
import com.example.cardemo.core.mvi.UiState
import com.example.cardemo.data.ux.UxRestrictionsRepository
import com.example.cardemo.data.ux.UxState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class UxScreenState(
    val ux: UxState = UxState.Unknown,
    val destinationQuery: String = "",
    val sampleItems: List<String> = (1..50).map { "Bài hát / địa điểm #$it" },
) : UiState

sealed interface UxIntent : UiIntent {
    data class DestinationQueryChanged(val text: String) : UxIntent
}


@HiltViewModel
class UxViewModel @Inject constructor(
    uxRestrictions: UxRestrictionsRepository,
) : MviViewModel<UxScreenState, UxIntent, Nothing>(UxScreenState()) {

    init {
        // Giữ nguyên nội dung đang gõ khi xe bắt đầu chạy: ô nhập chỉ bị khoá,
        // dừng xe là tiếp tục được (ISO 15005: tác vụ có thể gián đoạn và tiếp tục)
        uxRestrictions.state.reduceInto { copy(ux = it) }
    }

    override fun onIntent(intent: UxIntent) {
        when (intent) {
            is UxIntent.DestinationQueryChanged ->
                if (!currentState.ux.noKeyboard) setState { copy(destinationQuery = intent.text) }
        }
    }
}
