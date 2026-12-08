package com.example.cardemo.data.permission

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Process
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class PermissionItem(
    val name: String,
    val usedFor: String,
    val granted: Boolean,
    val exists: Boolean,
    /** vd "dangerous", "signature|privileged" – đọc thật từ hệ thống */
    val protection: String,
    /** dangerous -> xin được bằng hộp thoại runtime */
    val isRuntime: Boolean,
)

interface PermissionRepository {
    fun permissions(): List<PermissionItem>
    fun signingInfo(): List<Pair<String, String>>
}

class AndroidPermissionRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
) : PermissionRepository {

    /** Đồng bộ với <uses-permission> trong AndroidManifest. */
    private val carPermissions = listOf(
        "android.car.permission.CAR_SPEED" to "PERF_VEHICLE_SPEED",
        "android.car.permission.CAR_ENERGY" to "EV_BATTERY_LEVEL, INFO_EV_BATTERY_CAPACITY",
        "android.car.permission.CAR_POWERTRAIN" to "GEAR_SELECTION, PARKING_BRAKE_ON",
        "android.car.permission.CAR_INFO" to "INFO_MAKE, INFO_MODEL…",
        "android.car.permission.CAR_EXTERIOR_ENVIRONMENT" to "ENV_OUTSIDE_TEMPERATURE",
        "android.car.permission.CAR_EXTERIOR_LIGHTS" to "Đọc HEADLIGHTS_STATE",
        "android.car.permission.CONTROL_CAR_EXTERIOR_LIGHTS" to "Ghi HEADLIGHTS_SWITCH",
        "android.car.permission.CONTROL_CAR_CLIMATE" to "Đọc/ghi HVAC_*",
        "android.car.permission.CONTROL_CAR_DOORS" to "Đọc/ghi DOOR_LOCK, DOOR_POS",
    )

    override fun permissions(): List<PermissionItem> = carPermissions.map { (name, usedFor) ->
        val granted = ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED
        try {
            val info = packageManager.getPermissionInfo(name, 0)
            val base = when (info.protection) {
                PermissionInfo.PROTECTION_NORMAL -> "normal"
                PermissionInfo.PROTECTION_DANGEROUS -> "dangerous"
                PermissionInfo.PROTECTION_SIGNATURE -> "signature"
                PermissionInfo.PROTECTION_INTERNAL -> "internal"
                else -> "?"
            }
            val flags = buildList {
                if (info.protectionFlags and PermissionInfo.PROTECTION_FLAG_PRIVILEGED != 0) add("privileged")
                if (info.protectionFlags and PermissionInfo.PROTECTION_FLAG_DEVELOPMENT != 0) add("development")
                if (info.protectionFlags and PermissionInfo.PROTECTION_FLAG_APPOP != 0) add("appop")
            }
            PermissionItem(
                name = name,
                usedFor = usedFor,
                granted = granted,
                exists = true,
                protection = (listOf(base) + flags).joinToString("|"),
                isRuntime = info.protection == PermissionInfo.PROTECTION_DANGEROUS,
            )
        } catch (e: PackageManager.NameNotFoundException) {
            PermissionItem(name, usedFor, granted, exists = false, protection = "không có trên bản build này", isRuntime = false)
        }
    }

    /** Cách app được ký / cài – quyết định có được quyền signature|privileged hay không. */
    override fun signingInfo(): List<Pair<String, String>> {
        val ai = context.applicationInfo
        // Package "android" (framework-res) ký bằng platform key -> so chữ ký là biết
        val platformSigned = packageManager.checkSignatures("android", context.packageName) == PackageManager.SIGNATURE_MATCH
        return listOf(
            "Ký bằng platform key" to yesNo(platformSigned),
            "System app (FLAG_SYSTEM)" to yesNo(ai.flags and ApplicationInfo.FLAG_SYSTEM != 0),
            "Privileged (*/priv-app/)" to yesNo(ai.sourceDir.contains("/priv-app/")),
            "Đường dẫn APK" to ai.sourceDir,
            "UID / userId" to "${Process.myUid()} / ${Process.myUid() / 100_000}",
        )
    }

    private fun yesNo(b: Boolean) = if (b) "CÓ" else "không"
}
