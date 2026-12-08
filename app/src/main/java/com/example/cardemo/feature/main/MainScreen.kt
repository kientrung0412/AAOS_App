package com.example.cardemo.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cardemo.feature.climate.ClimateRoute
import com.example.cardemo.feature.dashboard.DashboardRoute
import com.example.cardemo.feature.displays.DisplaysRoute
import com.example.cardemo.feature.media.MediaRoute
import com.example.cardemo.feature.permissions.PermissionsRoute
import com.example.cardemo.feature.ux.UxRoute
import com.example.cardemo.feature.vhal.VhalRoute
import com.example.cardemo.ui.theme.CarDimens

@Composable
fun MainScreen(state: MainState, onIntent: (MainIntent) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxSize()) {
        NavigationRail(Modifier.fillMaxHeight()) {
            Destination.entries.forEach { d ->
                NavigationRailItem(
                    selected = d == state.destination,
                    onClick = { onIntent(MainIntent.Navigate(d)) },
                    icon = { Icon(d.icon, contentDescription = d.label) },
                    label = { Text(d.label, style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.heightIn(min = CarDimens.TouchTarget),
                )
            }
        }
        Column(Modifier.fillMaxSize()) {
            StatusBar(state)
            Box(Modifier.weight(1f)) {
                // Mỗi Route tự lấy ViewModel của nó qua hiltViewModel()
                when (state.destination) {
                    Destination.DASHBOARD -> DashboardRoute()
                    Destination.CLIMATE -> ClimateRoute()
                    Destination.VHAL -> VhalRoute()
                    Destination.UX -> UxRoute()
                    Destination.PERMISSIONS -> PermissionsRoute()
                    Destination.DISPLAYS -> DisplaysRoute()
                    Destination.MEDIA -> MediaRoute()
                }
            }
        }
    }
}

private val Destination.icon: ImageVector
    get() = when (this) {
        Destination.DASHBOARD -> Icons.Default.Home
        Destination.CLIMATE -> Icons.Default.Settings
        Destination.VHAL -> Icons.Default.Build
        Destination.UX -> Icons.Default.Warning
        Destination.PERMISSIONS -> Icons.Default.Lock
        Destination.DISPLAYS -> Icons.Default.Person
        Destination.MEDIA -> Icons.Default.PlayArrow
    }

@Composable
private fun StatusBar(state: MainState) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = CarDimens.ScreenPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(
            if (state.carConnected) "● CarService đã kết nối" else "○ Đang kết nối CarService…",
            color = if (state.carConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        Text("%.0f km/h".format(state.speedKmh), fontWeight = FontWeight.Bold)
        Text("Số ${state.gearLabel}", fontWeight = FontWeight.Bold)
        val scheme = MaterialTheme.colorScheme
        val (badge, color, onColor) = when {
            !state.ux.known -> Triple("CHƯA RÕ · hạn chế tối đa", scheme.tertiary, scheme.onTertiary)
            state.ux.requiresDistractionOptimization -> Triple("ĐANG LÁI · hạn chế UX", scheme.error, scheme.onError)
            else -> Triple("ĐỖ XE", scheme.secondary, scheme.onSecondary)
        }
        Text(
            badge,
            color = onColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .background(color, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}
