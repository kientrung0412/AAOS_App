package com.example.cardemo.data.display

import android.car.Car
import android.car.CarOccupantZoneManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserManager
import android.view.Display
import com.example.cardemo.core.car.CarConnection
import com.example.cardemo.data.vehicle.VhalAreas
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

data class DisplayEntry(
    val id: Int,
    val name: String,
    val size: String,
    val densityDpi: Int,
    val flags: String,
    val isDefault: Boolean,
)

data class OccupantZoneEntry(
    val zoneId: Int,
    val occupant: String,
    val seat: String,
    val displayIds: List<Int>,
)

interface DisplayRepository {
    /** Danh sách màn hình, phát lại khi có màn hình thêm / bớt / đổi. */
    val displays: Flow<List<DisplayEntry>>

    /** Mỗi ghế = một occupant zone, gắn với các display của ghế đó. */
    val occupantZones: Flow<List<OccupantZoneEntry>>

    fun userInfo(): List<Pair<String, String>>
}

class CarDisplayRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val displayManager: DisplayManager,
    private val userManager: UserManager,
    private val connection: CarConnection,
) : DisplayRepository {

    override val displays: Flow<List<DisplayEntry>> = callbackFlow {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { trySend(readDisplays()) }
            override fun onDisplayRemoved(displayId: Int) { trySend(readDisplays()) }
            override fun onDisplayChanged(displayId: Int) { trySend(readDisplays()) }
        }
        trySend(readDisplays())
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        awaitClose { displayManager.unregisterDisplayListener(listener) }
    }

    override val occupantZones: Flow<List<OccupantZoneEntry>> =
        connection.managerFlow<CarOccupantZoneManager>(Car.CAR_OCCUPANT_ZONE_SERVICE)
            .map { m -> m?.let(::readZones) ?: emptyList() }

    private fun readDisplays(): List<DisplayEntry> = displayManager.displays.map { d ->
        val dpi = runCatching { context.createDisplayContext(d).resources.displayMetrics.densityDpi }.getOrDefault(0)
        val flags = buildList {
            if (d.flags and Display.FLAG_PRIVATE != 0) add("PRIVATE")
            if (d.flags and Display.FLAG_PRESENTATION != 0) add("PRESENTATION")
            if (d.flags and Display.FLAG_SECURE != 0) add("SECURE")
        }.joinToString(", ").ifEmpty { "-" }
        DisplayEntry(
            id = d.displayId,
            name = d.name,
            size = "${d.mode.physicalWidth}×${d.mode.physicalHeight}",
            densityDpi = dpi,
            flags = flags,
            isDefault = d.displayId == Display.DEFAULT_DISPLAY,
        )
    }

    private fun readZones(m: CarOccupantZoneManager): List<OccupantZoneEntry> =
        m.allOccupantZones.map { zone ->
            OccupantZoneEntry(
                zoneId = zone.zoneId,
                occupant = when (zone.occupantType) {
                    CarOccupantZoneManager.OCCUPANT_TYPE_DRIVER -> "Tài xế"
                    CarOccupantZoneManager.OCCUPANT_TYPE_FRONT_PASSENGER -> "Hành khách trước"
                    CarOccupantZoneManager.OCCUPANT_TYPE_REAR_PASSENGER -> "Hành khách sau"
                    else -> "?"
                },
                seat = VhalAreas.seatLabel(zone.seat),
                displayIds = m.getDisplaysForOccupant(zone).map { it.displayId },
            )
        }

    override fun userInfo(): List<Pair<String, String>> {
        return listOf(
            "userId của process này" to (Process.myUid() / 100_000).toString(),
            "Là system user (user 0)?" to userManager.isSystemUser.toString(),
            "Headless system user mode" to UserManager.isHeadlessSystemUserMode().toString(),
            "Hỗ trợ đa người dùng" to UserManager.supportsMultipleUsers().toString(),
            "Số profile của user hiện tại" to userManager.userProfiles.size.toString(),
        )
    }
}
