package com.example.cardemo.data.charging

import javax.inject.Inject
import javax.inject.Singleton

data class Station(
    val id: Int,
    val name: String,
    val address: String,
    val distanceKm: Double,
    val powerKw: Int,
    val connector: String,
    val freePorts: Int,
    val totalPorts: Int,
    val lat: Double,
    val lng: Double,
)

interface StationRepository {
    fun nearbyStations(): List<Station>
    fun station(id: Int): Station?
}

/** Dữ liệu mẫu cho app template. App thật thay bằng API của nhà cung cấp trạm sạc. */
@Singleton
class InMemoryStationRepository @Inject constructor() : StationRepository {

    private val stations = listOf(
        Station(1, "Trạm sạc Landmark", "720A Điện Biên Phủ, Bình Thạnh", 1.2, 150, "CCS2", 3, 8, 10.7951, 106.7218),
        Station(2, "Trạm sạc Thảo Điền", "12 Quốc Hương, TP. Thủ Đức", 3.4, 60, "CCS2", 1, 4, 10.8031, 106.7325),
        Station(3, "Trạm sạc Phú Mỹ Hưng", "Nguyễn Lương Bằng, Quận 7", 7.9, 250, "CCS2", 6, 10, 10.7290, 106.7213),
        Station(4, "Trạm sạc Sân bay TSN", "Trường Sơn, Tân Bình", 6.1, 120, "CCS2/Type 2", 0, 6, 10.8135, 106.6640),
        Station(5, "Trạm sạc Bến Thành", "Lê Lai, Quận 1", 2.6, 30, "Type 2", 2, 2, 10.7714, 106.6950),
        Station(6, "Trạm sạc Gigamall", "240 Phạm Văn Đồng, Thủ Đức", 9.8, 180, "CCS2", 4, 12, 10.8275, 106.7215),
        Station(7, "Trạm sạc Vạn Hạnh Mall", "11 Sư Vạn Hạnh, Quận 10", 4.4, 60, "CCS2", 1, 2, 10.7707, 106.6696),
        Station(8, "Trạm sạc Aeon Tân Phú", "30 Bờ Bao Tân Thắng", 11.3, 120, "CCS2", 5, 8, 10.8010, 106.6170),
    )

    override fun nearbyStations(): List<Station> = stations.sortedBy { it.distanceKm }

    override fun station(id: Int): Station? = stations.firstOrNull { it.id == id }
}
