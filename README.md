# CarDemo – Android Automotive OS 15 · Jetpack Compose · MVI · Hilt

App demo cho **Android Automotive OS**, mặc định **Android 15 (API 35)**: UI Jetpack Compose, kiến trúc **MVI**, DI bằng **Hilt**.

## Android 15

* `minSdk = targetSdk = compileSdk = 35`: không còn nhánh tương thích phiên bản cũ.
* `CarPropertyManager.subscribePropertyEvents()` / `unsubscribePropertyEvents()` thay cho `registerCallback()` đã deprecated.
* Giới hạn min/max theo từng area lấy từ `CarPropertyConfig.getAreaIdConfig()` (`AreaIdConfig`).
* Edge-to-edge bắt buộc với targetSdk 35: `enableEdgeToEdge()` + `safeDrawingPadding()`.
* Chỉ dùng API công khai của Car SDK – không gọi `@SystemApi` bằng reflection.

## Tiêu chuẩn áp dụng

ISO không cấp chứng nhận cho một đoạn code: các tiêu chuẩn dưới đây là yêu cầu thiết kế, việc đánh giá tuân thủ
(đo thời gian liếc mắt, occlusion test, phân tích rủi ro an ninh…) do hãng xe thực hiện trên xe thật.
Bảng dưới cho biết yêu cầu nào đã được hiện thực trong code và ở đâu.

| Tiêu chuẩn | Yêu cầu | Hiện thực |
|---|---|---|
| **ISO 15008** – trình bày thông tin trên màn hình xe | Chữ đủ lớn, tương phản đủ, đọc được ngày & đêm | Mọi cỡ chữ ≥ 24 sp; tương phản ≥ 4.5:1; theme ngày/đêm theo `NIGHT_MODE` (`ui/theme/Theme.kt`) |
| **ISO 15005** – quản lý hội thoại khi lái | Tác vụ gián đoạn được và tiếp tục được; không đòi phản hồi trong thời gian giới hạn | Ô nhập bị khoá khi lái nhưng giữ nội dung; màn hình cấu hình ẩn khi lái nhưng giữ State; thông báo là banner cố định (`MessageBanner`), không dùng Toast |
| **ISO 16673** (occlusion) + Driver Distraction Guidelines của Google | Liếc ≤ 2 s, tác vụ ≤ 12 s tổng thời gian nhìn | `CarUxRestrictions`: giới hạn danh sách/độ dài chữ, tắt bàn phím, tắt video; inspector, quyền, đa màn hình chỉ dùng khi đỗ (`ParkedOnly`, `NO_SETUP`); vùng chạm ≥ 76 dp |
| **ISO 26262** – an toàn chức năng | App infotainment là QM, không gánh chức năng an toàn | Fail-safe: chưa biết trạng thái xe = coi như đang chạy; không mở khoá cửa / tắt đèn pha khi xe chưa đứng yên; kiểm tra area ID và khoảng giá trị trước khi ghi; xoá dữ liệu cũ khi mất kết nối CarService |
| **ISO/SAE 21434** – an ninh mạng ô tô | Least privilege, kiểm soát truy cập, giảm bề mặt tấn công | Chỉ khai báo quyền thật sự dùng; `MediaBrowserService` chỉ phục vụ client tin cậy (`MediaCallerValidator`); `HostValidator` allowlist ở bản release; `allowBackup=false`; release bật R8 |

| Chủ đề | Ở đâu trong code |
|---|---|
| Car API – `Car.createCar()`, `CarPropertyManager` | `core/car/CarConnection.kt`, `data/vehicle/CarPropertyVehicleRepository.kt` |
| VHAL – property ID, area ID, access, change mode, subscribe/callback | `data/vehicle/VhalIds.kt`, `feature/vhal/*` |
| Car UX Restrictions | `data/ux/*`, `ui/components/UxComposables.kt`, meta-data `distractionOptimized` |
| Quyền của xe, ký platform key | `data/permission/*`, `feature/permissions/*`, `platform/*`, buildType `platform` |
| Đa màn hình, đa người dùng | `data/display/*`, `feature/displays/*`, `feature/passenger/PassengerActivity.kt` |
| Car App Library (template) | `carapp/ChargingCarAppService.kt` |
| Media – `MediaBrowserService`, `MediaSession`, audio focus, audio zone | `media/*`, `data/media/*`, `data/audio/*`, `feature/media/*` |

## Kiến trúc

```
app/src/main/java/com/example/cardemo/
├── CarDemoApp.kt                 @HiltAndroidApp
├── core/
│   ├── mvi/MviViewModel.kt       UiState / UiIntent / UiEffect + base ViewModel
│   └── car/CarConnection.kt      @Singleton – một kết nối CarService cho cả app
├── di/AppModules.kt              @ApplicationScope, @IoDispatcher, system services, @Binds repository
├── data/                         Repository (interface + impl) – nguồn dữ liệu duy nhất
│   ├── vehicle/  ux/  permission/  display/  audio/  media/  charging/
├── feature/                      Mỗi màn hình: XxxViewModel.kt (Contract + VM) và XxxScreen.kt
│   ├── main/  dashboard/  climate/  vhal/  ux/  permissions/  displays/  media/  passenger/
├── media/                        DemoMediaService (@AndroidEntryPoint), TonePlayer, TrackCatalog
├── carapp/                       CarAppService + Screen (lấy dependency qua Hilt @EntryPoint)
└── ui/                           MainActivity (@AndroidEntryPoint), theme, components, CollectEffects
```

### Luồng MVI

```
 Screen (stateless) ──Intent──► ViewModel.handleIntent ──► Repository ──► CarService / VHAL
      ▲                                │                        │
      │                                ▼                        ▼ StateFlow (event từ VHAL)
      └──── State (StateFlow) ◄── setState / reduceInto ◄───────┘
      └──── Effect (Channel, một lần: toast, xin quyền, mở activity)
```

* Mỗi feature có `XxxState : UiState` (data class bất biến), `XxxIntent : UiIntent` và – chỉ khi cần Activity – `XxxEffect : UiEffect`; màn hình không có Effect dùng `Nothing`.
* `XxxRoute()` lấy ViewModel bằng `hiltViewModel()`, thu State/Effect rồi gọi `XxxScreen(state, onIntent)` – composable thuần, dễ preview và test.
* State chỉ đổi qua reducer (`setState { copy(...) }`) hoặc khi gộp Flow của repository (`flow.reduceInto { ... }`).
* Lệnh ghi xe trả `Result`; ViewModel **không cập nhật lạc quan** – State chỉ đổi khi VHAL gửi event xác nhận, lỗi thì đưa vào `State.message`.
* Việc cần Activity (xin quyền runtime, `startActivity` lên display khác) đi qua Effect để ViewModel không giữ Context.
* `UxState` lấy từ `MainViewModel` rồi cấp qua `LocalUxState`, nên mọi composable tự hạn chế được (ô nhập, danh sách, video).
* Trước khi CarService kết nối, `UxState.Unknown` coi như xe đang chạy (fail-safe).

### Hilt

* `CarConnection`, các repository giữ subscription VHAL và UX là `@Singleton`, chạy trên `@ApplicationScope`.
* Binder call (get/set property) chạy trên `@IoDispatcher`.
* `MediaClient` không scope: mỗi ViewModel có kết nối `MediaBrowser` riêng, đóng ở `onCleared()`.
* `DemoMediaService` và các Activity dùng `@AndroidEntryPoint`; `CarAppService` lấy `StationRepository` qua `@EntryPoint`.

## Build & chạy

Yêu cầu: Android Studio Ladybug trở lên, SDK Platform 35 (có sẵn `optional/android.car.jar` cho `useLibrary("android.car")`), AVD **Automotive Android 15** hoặc head unit AAOS 15.

```bash
./gradlew installDebug
```

Thay đổi tốc độ, số, nhiệt độ… trên emulator: *Extended controls* → **Car data**. Khi xe chạy, CarService chuyển sang driving state MOVING → `CarUxRestrictions` bật.

### Quyền

* **dangerous** (`CAR_SPEED`, `CAR_ENERGY`…): bấm nút xin quyền ở tab **Quyền**.
* **signature|privileged** (`CONTROL_CAR_CLIMATE`, `CONTROL_CAR_DOORS`…): phải ký platform key / cài privileged.

Tạo keystore từ `platform.pk8` + `platform.x509.pem` của bản build:

```bash
./platform/make_platform_keystore.sh <thư mục chứa key>
```

Build APK ký bằng platform key:

```bash
./gradlew assemblePlatform
```

Quyền chỉ ở mức `signature` thì cài APK đã ký là đủ. Quyền `privileged` cần APK nằm trong `/system/priv-app` kèm allowlist – khi build cùng image dùng `platform/Android.bp` (`certificate: "platform"`, `privileged: true`) và `platform/privapp-permissions-com.example.cardemo.xml`.

> Platform key thuộc về hãng xe. App bên thứ ba trên Play Store không có được nó, nên chỉ dùng quyền dangerous/normal hoặc đi qua Car App Library.

### Car App Library

Mở **EV Charging (Template)** trên launcher (cần Templates Host). Danh sách trạm sạc tự cắt theo `ConstraintManager.getContentLimit()`; mức pin đọc qua `CarHardwareManager`.

### Media

* App xuất hiện trong **Media Center** của AAOS nhờ `DemoMediaService`; hệ thống tự vẽ UI phát nhạc.
* Nhạc sinh bằng sóng sin qua `AudioTrack`, không cần file âm thanh.
* Tab **Media** → Phát → **Giả lập chỉ dẫn dẫn đường** để xem `LOSS_TRANSIENT_CAN_DUCK` rồi `GAIN`.

## Ghi chú

* Audio zone của từng ghế do CarAudioService tự định tuyến theo user; app bên thứ ba chỉ đặt `AudioAttributes.usage` đúng. Thông tin chi tiết của zone (`CarAudioManager`) là `@SystemApi` nên không dùng.
* App gộp app Compose, app media và app template vào một APK để tiện học; app phát hành thật nên tách riêng.
