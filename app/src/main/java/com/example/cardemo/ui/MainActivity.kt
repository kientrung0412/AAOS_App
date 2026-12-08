package com.example.cardemo.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardemo.feature.main.MainScreen
import com.example.cardemo.feature.main.MainViewModel
import com.example.cardemo.ui.components.LocalUxState
import com.example.cardemo.ui.theme.CarDemoTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15 (targetSdk 35) luôn vẽ edge-to-edge: chừa chỗ cho system bar / vùng cắt của màn hình xe
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CarDemoTheme {
                val viewModel: MainViewModel = hiltViewModel()
                val state by viewModel.state.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalUxState provides state.ux) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        MainScreen(state, viewModel::onIntent, Modifier.safeDrawingPadding())
                    }
                }
            }
        }
    }
}
