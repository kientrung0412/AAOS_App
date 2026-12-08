package com.example.cardemo.carapp

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.car.app.CarAppApiLevels
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.cardemo.data.charging.Station
import com.example.cardemo.data.charging.StationRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * App bên thứ ba dạng "sạc xe điện" dùng Car App Library.
 *
 * Khác với MainActivity (Compose tự vẽ), ở đây app KHÔNG vẽ UI: app chỉ trả về Template
 * (ListTemplate, PaneTemplate…) và host (Android Auto trên điện thoại, hoặc Templates Host trên AAOS)
 * sẽ vẽ theo chuẩn an toàn lái xe. Nhờ vậy cùng một code chạy được trên cả hai nền tảng,
 * và các giới hạn chống xao nhãng (số dòng, độ dài chữ…) do host tự áp dụng.
 */
class ChargingCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (debuggable) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            // Bản phát hành: chỉ cho phép host chính thức (Android Auto, AAOS templates host)
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    /**
     * CarAppService/Screen không phải lớp Hilt hỗ trợ @AndroidEntryPoint,
     * nên lấy dependency qua @EntryPoint từ SingletonComponent.
     */
    override fun onCreateSession(): Session {
        val entryPoint = EntryPointAccessors.fromApplication(applicationContext, CarAppEntryPoint::class.java)
        return ChargingSession(entryPoint.stationRepository())
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CarAppEntryPoint {
    fun stationRepository(): StationRepository
}

class ChargingSession(private val stations: StationRepository) : Session() {
    override fun onCreateScreen(intent: Intent): Screen = StationListScreen(carContext, stations)
}

class StationListScreen(
    carContext: CarContext,
    private val stations: StationRepository,
) : Screen(carContext), DefaultLifecycleObserver {

    private var batteryPercent: Float? = null

    // CarHardwareManager (Car App Library) – trên AAOS đọc từ VHAL, trên Android Auto đọc từ xe qua điện thoại.
    private val energyListener = OnCarDataAvailableListener<EnergyLevel> { energy ->
        val percent = energy.batteryPercent
        if (percent.status == CarValue.STATUS_SUCCESS) {
            batteryPercent = percent.value
            invalidate() // yêu cầu host gọi lại onGetTemplate()
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        if (carContext.carAppApiLevel < CarAppApiLevels.LEVEL_3) return
        runCatching {
            carContext.getCarService(CarHardwareManager::class.java).carInfo
                .addEnergyLevelListener(ContextCompat.getMainExecutor(carContext), energyListener)
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        if (carContext.carAppApiLevel < CarAppApiLevels.LEVEL_3) return
        runCatching {
            carContext.getCarService(CarHardwareManager::class.java).carInfo.removeEnergyLevelListener(energyListener)
        }
    }

    override fun onGetTemplate(): Template {
        // Host quy định số dòng tối đa (tương tự LIMIT_CONTENT của CarUxRestrictions).
        val limit = if (carContext.carAppApiLevel >= CarAppApiLevels.LEVEL_2) {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        } else {
            6
        }

        val list = ItemList.Builder()
        stations.nearbyStations().take(limit).forEach { s ->
            list.addItem(
                Row.Builder()
                    .setTitle(s.name)
                    .addText("%.1f km · %d kW · %s".format(s.distanceKm, s.powerKw, s.connector))
                    .addText(if (s.freePorts > 0) "${s.freePorts}/${s.totalPorts} cổng trống" else "Hết chỗ")
                    .setOnClickListener { screenManager.push(StationDetailScreen(carContext, s)) }
                    .setBrowsable(true)
                    .build(),
            )
        }

        val title = batteryPercent?.let { "Trạm sạc · Pin %.0f%%".format(it) } ?: "Trạm sạc gần bạn"
        return ListTemplate.Builder()
            .setTitle(title)
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(list.build())
            .build()
    }
}

class StationDetailScreen(carContext: CarContext, private val station: Station) : Screen(carContext) {

    private var charging = false

    /** Thông báo cố định trên màn hình thay vì toast tự biến mất (ISO 15005). */
    private var notice: String? = null

    override fun onGetTemplate(): Template {
        val s = station
        val pane = Pane.Builder()
            .addRow(Row.Builder().setTitle("Địa chỉ").addText(s.address).build())
            .addRow(Row.Builder().setTitle("Công suất").addText("${s.powerKw} kW · ${s.connector}").build())
            .addRow(
                Row.Builder().setTitle("Trạng thái")
                    .addText(notice ?: if (charging) "Đang sạc…" else "${s.freePorts}/${s.totalPorts} cổng trống")
                    .build(),
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (charging) "Dừng sạc" else "Bắt đầu sạc")
                    .setBackgroundColor(if (charging) CarColor.RED else CarColor.GREEN)
                    .setOnClickListener {
                        charging = !charging
                        notice = null
                        invalidate()
                    }
                    .build(),
            )
            .addAction(
                Action.Builder()
                    .setTitle("Chỉ đường")
                    .setOnClickListener {
                        // Giao cho app dẫn đường mặc định của xe
                        runCatching {
                            carContext.startCarApp(
                                Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=${s.lat},${s.lng}(${Uri.encode(s.name)})")),
                            )
                        }.onFailure {
                            notice = "Không có app dẫn đường"
                            invalidate()
                        }
                    }
                    .build(),
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setTitle(s.name)
            .setHeaderAction(Action.BACK)
            .build()
    }
}
