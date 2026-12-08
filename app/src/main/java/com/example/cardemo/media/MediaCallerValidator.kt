package com.example.cardemo.media

import android.Manifest
import android.content.pm.PackageManager
import android.os.Process
import javax.inject.Inject

/**
 * ISO/SAE 21434 – kiểm soát truy cập: MediaBrowserService là component exported,
 * nên chỉ trả thư viện cho client tin cậy:
 *  - chính app này,
 *  - tiến trình hệ thống,
 *  - app ký bằng platform key (Media Center, System UI của AAOS),
 *  - app được cấp MEDIA_CONTENT_CONTROL (quyền signature|privileged).
 * Luôn xác minh package thật sự thuộc UID gọi tới để tránh giả mạo tên package.
 */
class MediaCallerValidator @Inject constructor(
    private val packageManager: PackageManager,
) {
    fun isTrusted(packageName: String, uid: Int): Boolean {
        if (uid == Process.myUid() || uid == Process.SYSTEM_UID) return true
        if (packageManager.getPackagesForUid(uid)?.contains(packageName) != true) return false
        return packageManager.checkSignatures(PLATFORM_PACKAGE, packageName) == PackageManager.SIGNATURE_MATCH ||
            packageManager.checkPermission(Manifest.permission.MEDIA_CONTENT_CONTROL, packageName) ==
            PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val PLATFORM_PACKAGE = "android"
    }
}
