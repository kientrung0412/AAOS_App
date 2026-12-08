package com.example.cardemo.di

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.UserManager
import com.example.cardemo.data.audio.AudioRepository
import com.example.cardemo.data.audio.CarAudioRepository
import com.example.cardemo.data.charging.InMemoryStationRepository
import com.example.cardemo.data.charging.StationRepository
import com.example.cardemo.data.display.CarDisplayRepository
import com.example.cardemo.data.display.DisplayRepository
import com.example.cardemo.data.media.MediaBrowserClient
import com.example.cardemo.data.media.MediaClient
import com.example.cardemo.data.permission.AndroidPermissionRepository
import com.example.cardemo.data.permission.PermissionRepository
import com.example.cardemo.data.ux.CarUxRestrictionsRepository
import com.example.cardemo.data.ux.UxRestrictionsRepository
import com.example.cardemo.data.vehicle.CarPropertyVehicleRepository
import com.example.cardemo.data.vehicle.VehicleRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Scope sống cùng process – cho repository singleton giữ subscription với CarService. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Binder call tới CarService (get/set property) chạy trên IO. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}

@Module
@InstallIn(SingletonComponent::class)
object SystemServicesModule {
    @Provides
    fun provideAudioManager(@ApplicationContext context: Context): AudioManager =
        context.getSystemService(AudioManager::class.java)

    @Provides
    fun provideDisplayManager(@ApplicationContext context: Context): DisplayManager =
        context.getSystemService(DisplayManager::class.java)

    @Provides
    fun provideUserManager(@ApplicationContext context: Context): UserManager =
        context.getSystemService(UserManager::class.java)

    @Provides
    fun providePackageManager(@ApplicationContext context: Context): PackageManager = context.packageManager
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindVehicleRepository(impl: CarPropertyVehicleRepository): VehicleRepository

    @Binds
    @Singleton
    abstract fun bindUxRestrictionsRepository(impl: CarUxRestrictionsRepository): UxRestrictionsRepository

    @Binds
    abstract fun bindPermissionRepository(impl: AndroidPermissionRepository): PermissionRepository

    @Binds
    abstract fun bindDisplayRepository(impl: CarDisplayRepository): DisplayRepository

    @Binds
    abstract fun bindAudioRepository(impl: CarAudioRepository): AudioRepository

    /** Không scope: mỗi ViewModel có một kết nối MediaBrowser riêng, đóng trong onCleared(). */
    @Binds
    abstract fun bindMediaClient(impl: MediaBrowserClient): MediaClient

    @Binds
    @Singleton
    abstract fun bindStationRepository(impl: InMemoryStationRepository): StationRepository
}
