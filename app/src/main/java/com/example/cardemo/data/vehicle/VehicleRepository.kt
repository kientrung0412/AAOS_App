package com.example.cardemo.data.vehicle

import kotlinx.coroutines.flow.StateFlow

data class HvacCapabilities(
    val areaIds: List<Int> = emptyList(),
    val minC: Float = 16f,
    val maxC: Float = 28f,
    val fanMin: Int = 0,
    val fanMax: Int = 6,
)

/** Ảnh chụp dữ liệu xe mới nhất mà VHAL đã gửi về. null = chưa có / xe không hỗ trợ / thiếu quyền. */
data class VehicleState(
    val connected: Boolean = false,
    val make: String? = null,
    val speedKmh: Float? = null,
    val gear: Int? = null,
    val parkingBrakeOn: Boolean? = null,
    val batteryLevelWh: Float? = null,
    val batteryCapacityWh: Float? = null,
    val outsideTempC: Float? = null,
    val hvac: HvacCapabilities = HvacCapabilities(),
    val hvacTempsC: Map<Int, Float> = emptyMap(),
    val hvacPowerOn: Boolean? = null,
    val fanSpeed: Int? = null,
    /** 0 = tắt, 1 = bật, 2 = đèn ban ngày */
    val headlightsState: Int? = null,
    val doorAreaIds: List<Int> = emptyList(),
    val doorLocked: Map<Int, Boolean> = emptyMap(),
) {
    val batteryPercent: Float?
        get() {
            val level = batteryLevelWh ?: return null
            val capacity = batteryCapacityWh ?: return null
            return if (capacity > 0f) (level / capacity * 100f).coerceIn(0f, 100f) else null
        }

    /**
     * Xe đứng yên. Chưa biết tốc độ (null) thì coi như ĐANG CHẠY – nguyên tắc fail-safe:
     * khi thiếu dữ liệu, chọn trạng thái hạn chế hơn.
     */
    val isStationary: Boolean get() = speedKmh?.let { it < STATIONARY_KMH } ?: false

    private companion object {
        const val STATIONARY_KMH = 0.5f
    }
}

data class PropertyConfigInfo(
    val propertyId: Int,
    val name: String,
    val areaIds: List<Int>,
    val access: Int,
    val changeMode: Int,
    val minSampleRate: Float,
    val maxSampleRate: Float,
    val valueType: String,
)

class VehicleException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Nguồn dữ liệu xe duy nhất của app (Single Source of Truth).
 *
 * Lệnh ghi:
 * - Kiểm tra area ID và khoảng giá trị theo CarPropertyConfig trước khi gửi (không tin dữ liệu từ UI).
 * - Từ chối lệnh có thể gây nguy hiểm khi xe đang chạy (mở khoá cửa, tắt đèn pha).
 *   App là thành phần QM (ISO 26262, không phải chức năng an toàn): ECU vẫn là bên quyết định cuối,
 *   kiểm tra ở đây chỉ là lớp phòng vệ bổ sung.
 * - Result.success nghĩa là VHAL đã NHẬN lệnh; [state] chỉ đổi khi VHAL gửi event xác nhận.
 */
interface VehicleRepository {
    val state: StateFlow<VehicleState>

    /** Nhật ký get/set/subscribe/callback, mới nhất ở đầu. */
    val log: StateFlow<List<String>>

    /** Subscribe lại (vd. sau khi vừa được cấp quyền). */
    fun resubscribe()

    suspend fun setHvacTemperature(areaId: Int, celsius: Float): Result<Unit>
    suspend fun setHvacPower(on: Boolean): Result<Unit>
    suspend fun setFanSpeed(level: Int): Result<Unit>
    suspend fun setHeadlights(on: Boolean): Result<Unit>
    suspend fun setDoorLock(areaId: Int, locked: Boolean): Result<Unit>

    suspend fun propertyConfigs(): List<PropertyConfigInfo>
    suspend fun readValue(propertyId: Int, areaId: Int): Result<String>
}
