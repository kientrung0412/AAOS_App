package com.example.cardemo.data.vehicle

/**
 * Tiện ích giải mã Vehicle Property ID / Area ID (theo hardware/interfaces/automotive/vehicle).
 *
 * Cấu trúc 32-bit của một Vehicle Property ID:
 *
 *   0x 1   1   60   0207
 *      │   │   │    └── index (16 bit) – số thứ tự property
 *      │   │   └─────── value type: 0x10 STRING, 0x20 BOOLEAN, 0x40 INT32, 0x60 FLOAT, ...
 *      │   └─────────── area type:  1 GLOBAL, 3 WINDOW, 4 MIRROR, 5 SEAT, 6 DOOR, 7 WHEEL
 *      └─────────────── group:      1 SYSTEM (chuẩn AOSP), 2 VENDOR (OEM tự định nghĩa)
 *
 * Ví dụ PERF_VEHICLE_SPEED = 0x11600207 -> SYSTEM, GLOBAL, FLOAT, index 0x0207.
 */
/** android.car.VehicleGear (bitmask). */
object VehicleGear {
    const val NEUTRAL = 0x0001
    const val REVERSE = 0x0002
    const val PARK = 0x0004
    const val DRIVE = 0x0008

    fun label(gear: Int?): String = when (gear) {
        null -> "–"
        PARK -> "P"
        REVERSE -> "R"
        NEUTRAL -> "N"
        DRIVE -> "D"
        else -> if (gear >= 0x10) "M${Integer.numberOfTrailingZeros(gear) - 3}" else "?"
    }
}

/** Area ID: cho biết giá trị property thuộc vị trí nào (ghế nào, cửa nào…). */
object VhalAreas {
    const val GLOBAL = 0

    private val seats = linkedMapOf(
        0x0001 to "Hàng 1 trái", 0x0002 to "Hàng 1 giữa", 0x0004 to "Hàng 1 phải",
        0x0010 to "Hàng 2 trái", 0x0020 to "Hàng 2 giữa", 0x0040 to "Hàng 2 phải",
        0x0100 to "Hàng 3 trái", 0x0200 to "Hàng 3 giữa", 0x0400 to "Hàng 3 phải",
    )
    private val doors = linkedMapOf(
        0x00000001 to "Cửa trước trái", 0x00000004 to "Cửa trước phải",
        0x00000010 to "Cửa sau trái", 0x00000040 to "Cửa sau phải",
        0x00000100 to "Cửa hàng 3 trái", 0x00000400 to "Cửa hàng 3 phải",
        0x10000000 to "Nắp capo", 0x20000000 to "Cốp sau",
    )

    fun seatLabel(area: Int) = bits(area, seats)
    fun doorLabel(area: Int) = bits(area, doors)

    /** Nhãn theo loại area mã hoá trong property ID. */
    fun label(propertyId: Int, area: Int): String = when (VhalPropertyId.decode(propertyId).area) {
        "SEAT" -> seatLabel(area)
        "DOOR" -> doorLabel(area)
        "GLOBAL" -> "Global (0)"
        else -> "0x%X".format(area)
    }

    // Một area ID có thể gộp nhiều vị trí (vd 0x5 = hàng 1 trái + phải dùng chung 1 vùng điều hoà).
    private fun bits(area: Int, map: Map<Int, String>): String =
        if (area == 0) "Global (0)"
        else map.filterKeys { area and it != 0 }.values.joinToString(" + ").ifEmpty { "0x%X".format(area) }
}

object VhalPropertyId {
    data class Parts(val group: String, val area: String, val type: String, val index: Int)

    fun decode(id: Int): Parts {
        val group = when (id and 0xF0000000.toInt()) {
            0x10000000 -> "SYSTEM"
            0x20000000 -> "VENDOR"
            0x30000000 -> "BACKPORTED"
            else -> "?"
        }
        val area = when (id and 0x0F000000) {
            0x01000000 -> "GLOBAL"
            0x03000000 -> "WINDOW"
            0x04000000 -> "MIRROR"
            0x05000000 -> "SEAT"
            0x06000000 -> "DOOR"
            0x07000000 -> "WHEEL"
            0x08000000 -> "VENDOR"
            else -> "?"
        }
        val type = when (id and 0x00FF0000) {
            0x00100000 -> "STRING"
            0x00200000 -> "BOOLEAN"
            0x00400000 -> "INT32"
            0x00410000 -> "INT32_VEC"
            0x00500000 -> "INT64"
            0x00510000 -> "INT64_VEC"
            0x00600000 -> "FLOAT"
            0x00610000 -> "FLOAT_VEC"
            0x00700000 -> "BYTES"
            0x00E00000 -> "MIXED"
            else -> "?"
        }
        return Parts(group, area, type, id and 0xFFFF)
    }

    fun hex(id: Int) = "0x%08X".format(id)

    /** CarPropertyConfig.VEHICLE_PROPERTY_ACCESS_* */
    fun accessLabel(access: Int) = when (access) {
        1 -> "READ"
        2 -> "WRITE"
        3 -> "READ_WRITE"
        else -> "NONE"
    }

    /** CarPropertyConfig.VEHICLE_PROPERTY_CHANGE_MODE_* */
    fun changeModeLabel(mode: Int) = when (mode) {
        0 -> "STATIC (đọc 1 lần)"
        1 -> "ON_CHANGE (callback khi đổi)"
        2 -> "CONTINUOUS (callback theo tần số Hz)"
        else -> "?"
    }
}
