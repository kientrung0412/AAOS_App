package com.example.cardemo.feature.permissions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.ui.components.BigButton
import com.example.cardemo.ui.components.InfoRow
import com.example.cardemo.ui.components.MonoText
import com.example.cardemo.ui.components.ParkedOnly
import com.example.cardemo.ui.components.ScreenColumn
import com.example.cardemo.ui.components.SectionCard
import com.example.cardemo.ui.mvi.CollectEffects

@Composable
fun PermissionsRoute(viewModel: PermissionsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        viewModel.onIntent(PermissionsIntent.PermissionsResult(results))
    }
    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(PermissionsIntent.Refresh)
        onPauseOrDispose { }
    }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is PermissionsEffect.LaunchPermissionRequest -> launcher.launch(effect.permissions.toTypedArray())
        }
    }
    ParkedOnly { PermissionsScreen(state, viewModel::onIntent) }
}

@Composable
fun PermissionsScreen(state: PermissionsState, onIntent: (PermissionsIntent) -> Unit) {
    ScreenColumn {
        item {
            SectionCard("Cách app được ký & cài đặt") {
                state.signing.forEach { (k, v) -> InfoRow(k, v) }
            }
        }
        item {
            val count = state.requestable.size
            BigButton(
                if (count == 0) "Đã có đủ quyền runtime" else "Xin $count quyền runtime (dangerous)",
                onClick = { onIntent(PermissionsIntent.RequestRuntimePermissions) },
                enabled = count > 0,
            )
        }
        items(state.items, key = { it.name }) { p ->
            SectionCard(p.name.substringAfterLast('.'), subtitle = p.usedFor) {
                InfoRow("Mức bảo vệ", p.protection)
                InfoRow("Trạng thái", if (p.granted) "ĐÃ CẤP" else "chưa cấp")
                if (!p.granted && p.exists && !p.isRuntime) {
                    Text(
                        "Không xin được bằng hộp thoại: cần ký platform key hoặc cài vào /system/priv-app + allowlist.",
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
        item {
            SectionCard("Ký bằng platform key / cài privileged") {
                MonoText(
                    """
                    # 1. Tạo keystore từ platform.pk8 + platform.x509.pem của bản build
                    ./platform/make_platform_keystore.sh <thư mục chứa key>
                    # 2. Build APK ký bằng platform key
                    ./gradlew assemblePlatform
                    # 3a. quyền signature  -> cài APK là được cấp
                    # 3b. quyền privileged -> APK trong /system/priv-app + file allowlist
                    #     (platform/Android.bp + privapp-permissions-*.xml)
                    """.trimIndent(),
                )
                Text(
                    "Platform key thuộc về hãng xe/OEM: app bên thứ ba trên Play Store không bao giờ có được.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
