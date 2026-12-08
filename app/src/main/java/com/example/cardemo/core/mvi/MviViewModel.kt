package com.example.cardemo.core.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Toàn bộ những gì màn hình cần để vẽ. Bất biến (data class). */
interface UiState

/** Hành động người dùng / hệ thống gửi vào ViewModel. */
interface UiIntent

/**
 * Sự kiện một lần cần Activity (xin quyền, mở activity…) – không nằm trong State.
 * Màn hình không có Effect dùng `Nothing` làm kiểu E.
 * Thông báo cho tài xế KHÔNG đi qua Effect/Toast (tự biến mất theo thời gian, trái ISO 15005)
 * mà nằm trong State cho tới khi người dùng đóng.
 */
interface UiEffect

/**
 * Vòng MVI một chiều:
 *
 *   UI ──Intent──► ViewModel.onIntent ──► Repository
 *    ▲                       │
 *    └──── State ◄── reduce ─┘──► Effect (một lần) ──► UI
 *
 * - State chỉ được thay đổi qua [setState] (reducer thuần: State -> State).
 * - Dữ liệu từ repository (Flow) cũng đi vào State qua [reduceInto].
 * - UI không bao giờ gọi repository trực tiếp.
 */
abstract class MviViewModel<S : UiState, I : UiIntent, E : UiEffect>(initialState: S) : ViewModel() {

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<S> = _state.asStateFlow()

    private val _effects = Channel<E>(Channel.BUFFERED)
    val effects: Flow<E> = _effects.receiveAsFlow()

    protected val currentState: S get() = _state.value

    abstract fun onIntent(intent: I)

    protected fun setState(reducer: S.() -> S) = _state.update(reducer)

    protected fun sendEffect(effect: E) {
        viewModelScope.launch { _effects.send(effect) }
    }

    /** Thu một Flow của tầng data và gộp vào State. */
    protected fun <T> Flow<T>.reduceInto(reducer: S.(T) -> S) {
        viewModelScope.launch { collect { value -> setState { reducer(value) } } }
    }
}
