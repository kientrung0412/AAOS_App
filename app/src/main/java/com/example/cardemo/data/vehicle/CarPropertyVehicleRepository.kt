package com.example.cardemo.data.vehicle

import android.car.Car
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyConfig
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import com.example.cardemo.core.car.CarConnection
import com.example.cardemo.di.ApplicationScope
import com.example.cardemo.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Đọc / ghi / subscribe Vehicle Property qua CarPropertyManager (API Android 15).
 *
 *   ECU <-CAN/LIN-> VHAL (IVehicle) <-> CarService <-> CarPropertyManager <-> repository
 *
 * - getCarPropertyConfig(id) = null khi xe KHÔNG hỗ trợ property hoặc app CHƯA có quyền.
 * - subscribePropertyEvents(id, rateHz, callback): CONTINUOUS cần rate trong
 *   [minSampleRate, maxSampleRate]; ON_CHANGE chỉ nhận event khi giá trị đổi; STATIC chỉ đọc 1 lần.
 * - Giới hạn từng area (min/max) lấy từ AreaIdConfig.
 */
@Singleton
class CarPropertyVehicleRepository @Inject constructor(
    connection: CarConnection,
    @ApplicationScope private val scope: CoroutineScope,
    @IoDispatcher private val io: CoroutineDispatcher,
) : VehicleRepository {

    private val _state = MutableStateFlow(VehicleState())
    override val state: StateFlow<VehicleState> = _state.asStateFlow()

    private val _log = MutableStateFlow<List<String>>(emptyList())
    override val log: StateFlow<List<String>> = _log.asStateFlow()

    @Volatile
    private var manager: CarPropertyManager? = null

    private val callback = object : CarPropertyManager.CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) = onValue(value, fromCallback = true)

        override fun onErrorEvent(propertyId: Int, areaId: Int) {
            log("⚠ onErrorEvent ${name(propertyId)} area=0x%X".format(areaId))
        }
    }

    /** property -> sample rate mong muốn (Hz). */
    private val subscriptions = mapOf(
        VehiclePropertyIds.INFO_MAKE to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.INFO_EV_BATTERY_CAPACITY to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.PERF_VEHICLE_SPEED to CarPropertyManager.SENSOR_RATE_UI,
        VehiclePropertyIds.GEAR_SELECTION to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.PARKING_BRAKE_ON to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.EV_BATTERY_LEVEL to CarPropertyManager.SENSOR_RATE_NORMAL,
        VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE to CarPropertyManager.SENSOR_RATE_NORMAL,
        VehiclePropertyIds.HVAC_TEMPERATURE_SET to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.HVAC_POWER_ON to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.HVAC_FAN_SPEED to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.HEADLIGHTS_STATE to CarPropertyManager.SENSOR_RATE_ONCHANGE,
        VehiclePropertyIds.DOOR_LOCK to CarPropertyManager.SENSOR_RATE_ONCHANGE,
    )

    /** Property có tần số cao: không ghi log từng event. */
    private val continuous = setOf(
        VehiclePropertyIds.PERF_VEHICLE_SPEED,
        VehiclePropertyIds.EV_BATTERY_LEVEL,
        VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE,
    )

    init {
        scope.launch {
            connection.managerFlow<CarPropertyManager>(Car.PROPERTY_SERVICE).collect { m ->
                manager?.let { old -> runCatching { old.unsubscribePropertyEvents(callback) } }
                manager = m
                // Mất kết nối: xoá dữ liệu cũ để không hiển thị giá trị lỗi thời (fail-safe)
                _state.value = VehicleState(connected = m != null)
                if (m == null) {
                    log("CarService chưa sẵn sàng / mất kết nối")
                } else {
                    log("CarService sẵn sàng → CarPropertyManager")
                    withContext(io) { subscribeAll(m) }
                }
            }
        }
    }

    override fun resubscribe() {
        val m = manager ?: return
        scope.launch(io) {
            runCatching { m.unsubscribePropertyEvents(callback) }
            log("Subscribe lại tất cả property…")
            subscribeAll(m)
        }
    }

    private fun subscribeAll(m: CarPropertyManager) {
        for ((propId, wantedRate) in subscriptions) {
            val config = m.getCarPropertyConfig(propId)
            if (config == null) {
                log("✗ ${name(propId)}: xe không hỗ trợ hoặc app chưa có quyền")
                continue
            }
            updateCapabilities(config)
            config.areaIds.forEach { area -> readInitial(m, propId, area) }

            if (config.changeMode == CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_STATIC) continue

            val rate = if (config.changeMode == CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_CONTINUOUS) {
                wantedRate.coerceIn(config.minSampleRate, config.maxSampleRate)
            } else {
                CarPropertyManager.SENSOR_RATE_ONCHANGE
            }
            val ok = runCatching { m.subscribePropertyEvents(propId, rate, callback) }
                .onFailure { log("✗ subscribe ${name(propId)}: ${it.javaClass.simpleName}") }
                .getOrDefault(false)
            if (ok) log("✓ subscribe ${name(propId)} @ $rate Hz")
        }
    }

    private fun updateCapabilities(config: CarPropertyConfig<*>) {
        val areas = config.areaIds.toList()
        val area = config.getAreaIdConfig(areas.firstOrNull() ?: return)
        when (config.propertyId) {
            VehiclePropertyIds.HVAC_TEMPERATURE_SET -> _state.update {
                it.copy(
                    hvac = it.hvac.copy(
                        areaIds = areas,
                        minC = area.minValue as? Float ?: it.hvac.minC,
                        maxC = area.maxValue as? Float ?: it.hvac.maxC,
                    ),
                )
            }

            VehiclePropertyIds.HVAC_FAN_SPEED -> _state.update {
                it.copy(
                    hvac = it.hvac.copy(
                        fanMin = area.minValue as? Int ?: it.hvac.fanMin,
                        fanMax = area.maxValue as? Int ?: it.hvac.fanMax,
                    ),
                )
            }

            VehiclePropertyIds.DOOR_LOCK -> _state.update { it.copy(doorAreaIds = areas) }
        }
    }

    private fun readInitial(m: CarPropertyManager, propId: Int, area: Int) {
        runCatching { m.getProperty<Any>(propId, area) }
            .onSuccess { onValue(it, fromCallback = false) }
            .onFailure { log("✗ get ${name(propId)} area=0x%X: %s".format(area, it.javaClass.simpleName)) }
    }

    private fun onValue(v: CarPropertyValue<*>, fromCallback: Boolean) {
        if (v.status != CarPropertyValue.STATUS_AVAILABLE) {
            log("… ${name(v.propertyId)} không khả dụng (status=${v.status})")
            return
        }
        val raw = v.value
        _state.update { s ->
            when (v.propertyId) {
                VehiclePropertyIds.INFO_MAKE -> s.copy(make = raw as? String)
                // VHAL trả m/s; lùi xe có thể âm
                VehiclePropertyIds.PERF_VEHICLE_SPEED -> s.copy(speedKmh = (raw as? Float)?.let { abs(it) * 3.6f })
                VehiclePropertyIds.GEAR_SELECTION -> s.copy(gear = raw as? Int)
                VehiclePropertyIds.PARKING_BRAKE_ON -> s.copy(parkingBrakeOn = raw as? Boolean)
                VehiclePropertyIds.EV_BATTERY_LEVEL -> s.copy(batteryLevelWh = raw as? Float)
                VehiclePropertyIds.INFO_EV_BATTERY_CAPACITY -> s.copy(batteryCapacityWh = raw as? Float)
                VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE -> s.copy(outsideTempC = raw as? Float)
                VehiclePropertyIds.HVAC_TEMPERATURE_SET ->
                    (raw as? Float)?.let { s.copy(hvacTempsC = s.hvacTempsC + (v.areaId to it)) } ?: s
                VehiclePropertyIds.HVAC_POWER_ON -> s.copy(hvacPowerOn = raw as? Boolean)
                VehiclePropertyIds.HVAC_FAN_SPEED -> s.copy(fanSpeed = raw as? Int)
                VehiclePropertyIds.HEADLIGHTS_STATE -> s.copy(headlightsState = raw as? Int)
                VehiclePropertyIds.DOOR_LOCK ->
                    (raw as? Boolean)?.let { s.copy(doorLocked = s.doorLocked + (v.areaId to it)) } ?: s
                else -> s
            }
        }
        if (fromCallback && v.propertyId !in continuous) {
            log("← ${name(v.propertyId)} [${VhalAreas.label(v.propertyId, v.areaId)}] = ${formatValue(raw)}")
        }
    }

    // ---------------- Ghi: kiểm tra -> gửi -> chờ VHAL xác nhận ----------------

    override suspend fun setHvacTemperature(areaId: Int, celsius: Float): Result<Unit> {
        val hvac = _state.value.hvac
        if (areaId !in hvac.areaIds) return reject("Vùng ghế 0x%X không có điều hoà".format(areaId))
        if (celsius !in hvac.minC..hvac.maxC) return reject("Nhiệt độ phải trong ${hvac.minC}–${hvac.maxC} °C")
        return write("HVAC_TEMPERATURE_SET [${VhalAreas.seatLabel(areaId)}] = $celsius") {
            it.setFloatProperty(VehiclePropertyIds.HVAC_TEMPERATURE_SET, areaId, celsius)
        }
    }

    override suspend fun setHvacPower(on: Boolean): Result<Unit> = write("HVAC_POWER_ON = $on") { m ->
        configAreas(m, VehiclePropertyIds.HVAC_POWER_ON).forEach { area ->
            m.setBooleanProperty(VehiclePropertyIds.HVAC_POWER_ON, area, on)
        }
    }

    override suspend fun setFanSpeed(level: Int): Result<Unit> {
        val hvac = _state.value.hvac
        if (level !in hvac.fanMin..hvac.fanMax) return reject("Mức quạt phải trong ${hvac.fanMin}–${hvac.fanMax}")
        return write("HVAC_FAN_SPEED = $level") { m ->
            configAreas(m, VehiclePropertyIds.HVAC_FAN_SPEED).forEach { area ->
                m.setIntProperty(VehiclePropertyIds.HVAC_FAN_SPEED, area, level)
            }
        }
    }

    // Đọc qua HEADLIGHTS_STATE, điều khiển qua HEADLIGHTS_SWITCH (CONTROL_CAR_EXTERIOR_LIGHTS)
    override suspend fun setHeadlights(on: Boolean): Result<Unit> {
        if (!on && !_state.value.isStationary) return reject("Không tắt đèn pha khi xe đang chạy")
        return write("HEADLIGHTS_SWITCH = ${if (on) 1 else 0}") {
            it.setIntProperty(VehiclePropertyIds.HEADLIGHTS_SWITCH, VhalAreas.GLOBAL, if (on) 1 else 0)
        }
    }

    override suspend fun setDoorLock(areaId: Int, locked: Boolean): Result<Unit> {
        if (areaId !in _state.value.doorAreaIds) return reject("Cửa 0x%X không tồn tại".format(areaId))
        if (!locked && !_state.value.isStationary) return reject("Chỉ mở khoá cửa khi xe đứng yên")
        return write("DOOR_LOCK [${VhalAreas.doorLabel(areaId)}] = $locked") {
            it.setBooleanProperty(VehiclePropertyIds.DOOR_LOCK, areaId, locked)
        }
    }

    private fun configAreas(m: CarPropertyManager, propId: Int): IntArray =
        m.getCarPropertyConfig(propId)?.areaIds ?: intArrayOf()

    private fun reject(reason: String): Result<Unit> {
        log("✗ từ chối: $reason")
        return Result.failure(VehicleException(reason))
    }

    private suspend fun write(description: String, block: (CarPropertyManager) -> Unit): Result<Unit> =
        withContext(io) {
            val m = manager ?: return@withContext Result.failure(VehicleException("Chưa kết nối CarService"))
            runCatching { block(m) }
                .onSuccess { log("→ set $description (chờ VHAL xác nhận)") }
                .recoverCatching { e ->
                    log("✗ $description: ${e.javaClass.simpleName}")
                    throw when (e) {
                        is SecurityException -> VehicleException("Thiếu quyền ghi $description", e)
                        is IllegalArgumentException -> VehicleException("Xe không hỗ trợ $description", e)
                        else -> VehicleException("Không ghi được $description", e)
                    }
                }
        }

    // ---------------- Inspector ----------------

    override suspend fun propertyConfigs(): List<PropertyConfigInfo> = withContext(io) {
        // getPropertyList() chỉ trả property app có quyền đọc hoặc ghi
        manager?.propertyList.orEmpty().map { c ->
            PropertyConfigInfo(
                propertyId = c.propertyId,
                name = name(c.propertyId),
                areaIds = c.areaIds.toList(),
                access = c.access,
                changeMode = c.changeMode,
                minSampleRate = c.minSampleRate,
                maxSampleRate = c.maxSampleRate,
                valueType = c.propertyType.simpleName,
            )
        }.sortedBy { it.name }
    }

    override suspend fun readValue(propertyId: Int, areaId: Int): Result<String> = withContext(io) {
        val m = manager ?: return@withContext Result.failure(VehicleException("Chưa kết nối CarService"))
        runCatching {
            val v = m.getProperty<Any>(propertyId, areaId)
            if (v.status == CarPropertyValue.STATUS_AVAILABLE) formatValue(v.value) else "status=${v.status}"
        }
    }

    private fun name(propId: Int): String = VehiclePropertyIds.toString(propId)

    private fun log(message: String) =
        _log.update { (listOf("${LocalTime.now().format(TIME_FORMAT)}  $message") + it).take(MAX_LOG) }

    private companion object {
        const val MAX_LOG = 60
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    }
}

/** Giá trị VHAL: số, chuỗi, boolean, hoặc mảng (Integer[] / Float[] / Long[]) và byte[]. */
internal fun formatValue(value: Any?): String = when (value) {
    is Float -> "%.2f".format(value)
    is Array<*> -> value.contentToString()
    is ByteArray -> value.joinToString(" ") { "%02X".format(it) }
    else -> value.toString()
}
