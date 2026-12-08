package com.example.cardemo.core.car

import android.car.Car
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Một kết nối CarService duy nhất cho cả app (Hilt @Singleton).
 *
 * Car.createCar(context, handler, CAR_WAIT_TIMEOUT_DO_NOT_WAIT, listener):
 *  - không chặn main thread; listener báo ready=true khi CarService sẵn sàng.
 *  - CarService crash/restart -> ready=false, rồi tự kết nối lại với ready=true:
 *    mọi Car*Manager phải lấy lại, nên repository nghe [car] thay vì giữ Manager cố định.
 */
@Singleton
class CarConnection @Inject constructor(@ApplicationContext context: Context) {

    private val _car = MutableStateFlow<Car?>(null)
    val car: StateFlow<Car?> = _car.asStateFlow()

    @Suppress("unused")
    private val carInstance: Car = Car.createCar(
        context,
        Handler(Looper.getMainLooper()),
        Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT,
    ) { car, ready ->
        Log.i(TAG, "CarService ready=$ready")
        _car.value = if (ready) car else null
    }

    /** Phát Manager mới mỗi lần CarService (kết nối lại). */
    @Suppress("UNCHECKED_CAST")
    fun <T> managerFlow(serviceName: String): Flow<T?> =
        car.map { c -> runCatching { c?.getCarManager(serviceName) as T? }.getOrNull() }

    private companion object {
        const val TAG = "CarConnection"
    }
}
