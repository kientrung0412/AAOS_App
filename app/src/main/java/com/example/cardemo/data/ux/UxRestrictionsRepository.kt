package com.example.cardemo.data.ux

import android.car.Car
import android.car.drivingstate.CarUxRestrictions
import android.car.drivingstate.CarUxRestrictionsManager
import com.example.cardemo.core.car.CarConnection
import com.example.cardemo.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hạn chế UX hiện tại. Khi requiresDistractionOptimization = false (xe đỗ) mọi cờ bị bỏ qua.
 * Các giới hạn số (21 mục, 120 ký tự…) do OEM cấu hình trong car_ux_restrictions_map.xml.
 */
data class UxState(
    val requiresDistractionOptimization: Boolean,
    val activeRestrictions: Int,
    val maxCumulativeContentItems: Int,
    val maxStringLength: Int,
    val maxContentDepth: Int,
    val known: Boolean,
) {
    fun has(flag: Int) = requiresDistractionOptimization && (activeRestrictions and flag) != 0

    val noKeyboard get() = has(CarUxRestrictions.UX_RESTRICTIONS_NO_KEYBOARD)
    val noVideo get() = has(CarUxRestrictions.UX_RESTRICTIONS_NO_VIDEO)
    val noFiltering get() = has(CarUxRestrictions.UX_RESTRICTIONS_NO_FILTERING)
    val limitContent get() = has(CarUxRestrictions.UX_RESTRICTIONS_LIMIT_CONTENT)
    val limitStringLength get() = has(CarUxRestrictions.UX_RESTRICTIONS_LIMIT_STRING_LENGTH)

    /** Màn hình cấu hình / công cụ (cài đặt, quyền, inspector) chỉ dùng khi xe đỗ. */
    val noSetup get() = has(CarUxRestrictions.UX_RESTRICTIONS_NO_SETUP)

    companion object {
        /** Fail-safe: chưa biết trạng thái xe thì coi như đang chạy (hạn chế tối đa). */
        val Unknown = UxState(
            requiresDistractionOptimization = true,
            activeRestrictions = CarUxRestrictions.UX_RESTRICTIONS_FULLY_RESTRICTED,
            maxCumulativeContentItems = 21,
            maxStringLength = 120,
            maxContentDepth = 3,
            known = false,
        )

        val FLAGS = listOf(
            CarUxRestrictions.UX_RESTRICTIONS_NO_DIALPAD to "NO_DIALPAD",
            CarUxRestrictions.UX_RESTRICTIONS_NO_FILTERING to "NO_FILTERING",
            CarUxRestrictions.UX_RESTRICTIONS_LIMIT_STRING_LENGTH to "LIMIT_STRING_LENGTH",
            CarUxRestrictions.UX_RESTRICTIONS_NO_KEYBOARD to "NO_KEYBOARD",
            CarUxRestrictions.UX_RESTRICTIONS_NO_VIDEO to "NO_VIDEO",
            CarUxRestrictions.UX_RESTRICTIONS_LIMIT_CONTENT to "LIMIT_CONTENT",
            CarUxRestrictions.UX_RESTRICTIONS_NO_SETUP to "NO_SETUP",
            CarUxRestrictions.UX_RESTRICTIONS_NO_TEXT_MESSAGE to "NO_TEXT_MESSAGE",
            CarUxRestrictions.UX_RESTRICTIONS_NO_VOICE_TRANSCRIPTION to "NO_VOICE_TRANSCRIPTION",
        )
    }
}

interface UxRestrictionsRepository {
    val state: StateFlow<UxState>
}

/**
 * CarService tính driving state (PARKED / IDLING / MOVING) từ tốc độ, số, phanh tay (VHAL),
 * rồi tra car_ux_restrictions_map.xml để ra bộ hạn chế cho từng màn hình.
 * Màn hình hành khách thường được cấu hình BASELINE dù xe đang chạy.
 */
@Singleton
class CarUxRestrictionsRepository @Inject constructor(
    connection: CarConnection,
    @ApplicationScope scope: CoroutineScope,
) : UxRestrictionsRepository {

    private val _state = MutableStateFlow(UxState.Unknown)
    override val state: StateFlow<UxState> = _state.asStateFlow()

    private var manager: CarUxRestrictionsManager? = null

    init {
        scope.launch {
            connection.managerFlow<CarUxRestrictionsManager>(Car.CAR_UX_RESTRICTION_SERVICE).collect { m ->
                runCatching { manager?.unregisterListener() }
                manager = m
                if (m == null) {
                    _state.value = UxState.Unknown
                    return@collect
                }
                m.registerListener { restrictions -> _state.value = restrictions.toUxState() }
                m.currentCarUxRestrictions?.let { _state.value = it.toUxState() }
            }
        }
    }

    private fun CarUxRestrictions.toUxState() = UxState(
        requiresDistractionOptimization = isRequiresDistractionOptimization,
        activeRestrictions = activeRestrictions,
        maxCumulativeContentItems = maxCumulativeContentItems,
        maxStringLength = maxRestrictedStringLength,
        maxContentDepth = maxContentDepth,
        known = true,
    )
}
