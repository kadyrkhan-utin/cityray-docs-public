# Cityray G426_J1 — параметры и API

Снято с головного устройства Geely Cityray (G426_J1) 07.12.2026.
Единый справочник: только параметры и API. Машиночитаемая копия — `cityray.json`.

---

# 1. Параметры

## 1.1 Идентификация

| Параметр | Значение |
|---|---|
| Автомобиль | Geely Cityray / Boyue Cool, платформа **G426** |
| Модель ГУ | **G426_J1** |
| Производитель | **QTI** (Qualcomm Technologies, Inc.) |
| Платформа | **Android Automotive (AAOS)** в виртуализации **QVM** (гость Android под QNX-хостом) |
| Android | **11**, API **30** |
| Сборка | `RQ3A.211001.001` (`ecarx-userdebug 11 RQ3A.211001.001 330 test-keys`), 11.05.2025 |
| Fingerprint | `qti/ecarx/ecarx:11/RQ3A.211001.001/330:userdebug/test-keys` |
| Тип сборки | **userdebug**, `test-keys`, `ro.debuggable=1` |
| Патч безопасности | **2021-12-01** |
| Ядро | `5.4.86-qgki-debug-gbc0473b5be02-dirty`, сборка 11.05.2025 |
| Версия OneOS-сервисов | `1.0.20250508G(19b)` |
| Локаль / TZ | `ru-RU` / `Asia/Oral` |
| Google Play Services | **нет** (microG: `app.revanced.android.gms`) |
| Features | 56 шт.: automotive, ethernet, broadcastradio, wifi, bluetooth/LE, camera(+front/autofocus), GPS, touchscreen, USB host/accessory, Vulkan, GLES 3.2 и др. |

## 1.2 Железо

| Параметр | Значение |
|---|---|
| SoC | Qualcomm Snapdragon 855/860 (SM8150) |
| Ядра | 8: 4× Cortex-A76 (0x804) + 4× Cortex-A55 (0x805); в контейнере видно 6 |
| Архитектура | ARMv8-A, 64-bit |
| ABI | **arm64-v8a**, `armeabi-v7a`, `armeabi` (508 64-битных и 404 32-битных библиотеки) |
| RAM | **10,06 GiB** (10 ГБ), swap 4 GiB |
| Накопитель | флеш **128 ГБ** (заявлено), userdata 58 ГБ, свободно ~36 ГБ |
| Диагональ | ≈ 13.2″ (для модели), физическая плотность ≈ 182 dpi |
| Ввод | тачскрин (QVM virtio-input), клавиатура (QVM virtio-input) |
| Сеть | Wi-Fi (`wlan0`), Ethernet, Bluetooth, broadcast radio |
| GNSS | `DeadReckoningService` |
| Аудио | Bosch HAL audio tuning (`com.bosch.cm.hal.audiotuning_server`), DSP |

## 1.3 Экран

| Параметр | Значение |
|---|---|
| Разрешение | **1440 × 1920 px** |
| Ориентация | **портрет** |
| Плотность | физическая **160 dpi**, override **164 dpi** (runtime) |
| Размер в dp | ≈ **1405 × 1873 dp** |
| smallestWidth | ≈ **1405 dp** (large/tablet) |

## 1.4 Системное ПО

| Параметр | Значение |
|---|---|
| Системных приложений | 45 в `/system/app`, 41 в `/system/priv-app` |
| Всего пакетов | 80 записей `pkg.query` → **76 уникальных** (см. `packages.csv`) |
| Ключевые системные | `CarService`, `ECarXCarService`, `oneOS_ApiService`, `oneOS_Hvac`, `oneOS_MediaCenter`, `oneOS_InputService`, `WebServer`, `DiagnosticService`, `OTAService`, `LifeControlService`, `DIMInteraction` |

## 1.5 Доступ

| Параметр | Значение |
|---|---|
| ADB | **включён**: USB-отладка ON, отладка по Wi-Fi ON (TLS + pairing по 6-значному коду) |
| Developer options | **включены** |
| Root | штатного нет (`su` требует пароль, Magisk отсутствует) |
| Shizuku | не запущен |

---

# 2. API

## 2.1 Сводка

| API | Тип | Доступность стороннему APK |
|---|---|---|
| **OneOS OpenAPI** (`com.geely.lib.oneosapi`) | AIDL bound service | ❌ белый список пакетов |
| **eCarX GKUI OpenAPI** (`com.ecarx.sdk.*`) | framework SDK | ❌ `IPolicy` + PKI |
| **Android Car API** (`android.car.*`) | CarService | ❌ signature/privileged |
| **Экспортированные компоненты** | content://, services, receivers | ⚠️ объявлены открытыми, часть проверяет вызывающего внутри |
| **Локальные сетевые интерфейсы** | TCP/unix | ⚠️ требуют разбора протокола |

## 2.2 OneOS OpenAPI

- Сервис: `com.geely.service.oneosapi.OneOSApiService` (`exported=true`, `persistent=true`, `sharedUserId=android.uid.system`).
- AIDL: `IServiceManager`, `IServiceManagerCallback`, `device.IDevice`, `mediacenter.IMediaCenter`,
  `mediacenter.ICarSpeedManager`, `mediacenter.IHeartbeatPacket`, `input.IInputManager`, `input.IInputListener`,
  `gesture.IGestureManager`, `gesture.IGestureEventNotifyCallback`, `appstore.IAppStoreInterface`,
  `appstore.IAppStoreSearchCallback`, `appstore.IAppStoreTaskCallback`, `camera.ICameraInterface`,
  `linkmanager.ILinkManager`.
- Авторизация: белый список пакетов (`media_hmi_package`, `vr_service_package`), иначе
  `RemoteException: "No Authorization to getService [<service>] for [<caller>]"`.
- Статус: **закрыт** для сторонних приложений.

## 2.3 eCarX GKUI OpenAPI

- Артефакты: `ecarx-gkui-openapi-impl.jar` (+ boot vdex), `ecarx.adaptapi.jar`, `ecarx.car.jar`.
- Классы: `ECarXAPIBase`, `IServiceManager`, `openapi.IDevice`, `openapi.IPolicy`, `openapi.IBt`,
  `bt.BtAPI` (`IA2dp`, `IAvrcp`, `IHfp`), `havc.HavcAPI`/`IHavc`, `evs.EvsAPI`, `dvr.DVRAPI`,
  `navi.NaviAPI`, `push.PushAPI`, `policy.StateAPI`, `pki.PKIAPI`.
- Авторизация: `IPolicy`/PKI.
- Статус: **закрыт** для сторонних приложений.

## 2.4 Android Car API (AAOS)

- `android.car.jar`, `car-frameworks-service.jar`, `CarService` (`com.android.car`, v11), `ECarXCarService` (`com.ecarx.car`).
- 92 разрешения `android.car.permission.*`:
  - `normal`: `CAR_ENERGY`, `CAR_SPEED`;
  - `normal (0x0)`: `READ_CAR_DISPLAY_UNITS`, `CONTROL_CAR_DISPLAY_UNITS`, `CAR_ENERGY_PORTS`, `CAR_INFO`, `CAR_EXTERIOR_ENVIRONMENT`, `CAR_POWERTRAIN`;
  - `signature|privileged` — остальные 80 (климат, двери, окна, сиденья, пробег, шины, диагностика, громкость и т.д.).
- Полный список с protectionLevel — в `cityray.json` → `apis[android.car].permissions`.

## 2.5 Экспортированные компоненты (без `android:permission`)

| Пакет | Компонент | Тип | Что это |
|---|---|---|---|
| `com.geely.hvac` | `content://com.geely.hvac` | provider | HVAC-панель: URI `hvac/query`, проекции `open`/`close`/`getVisibility` |
| `com.geely.lifeControl` | `LifeControlService` | service | action `android.intent.action.LIFECONTROL_SERVICE` |
| `com.autolink.miscservice` | `VehicleWindowService` | service | окна ТС |
| `com.autolink.miscservice` | `VarientService` | service | варианты/конфигурация ГУ |
| `com.autolink.miscservice` | `KeystoreService` | service | ключи/крипто |
| `com.autolink.diagnosticservice` | `DiagnosticService` | service | диагностика ТС |
| `com.autolink.otaservice` | `OTAService`, `OTAFdbusService` | service | обновления ПО |
| `com.autolink.carproxyservice` | `CarProxyService` | service | прокси car-API |
| `com.autolink.dcm` | `DeviceConnectService` | service | подключение телефона |
| `com.autolink.bluetoothservice` | `BluetoothService` | service | BT-стек вендора |
| `com.autolink.audioextservice` | `AudioExtService`, `AudioExtControlService` | service | внешний аудио-контроль |
| `com.autolink.multiwindow.service` | `MultiWindowService` | service | мультиоконность |
| `com.autolink.powerservice` | `PowerService` | service | питание/сон |
| `com.autolink.hardkeyservice` | `HardKeyAdapterService` | service | аппаратные кнопки |
| `com.autolink.tcamservice` | `TcamService`, `XCallService`, `TBoxService` | service | телематика/T-Box |
| `com.autolink.timesync.service` | `TimeSyncService` | service | синхронизация времени |
| `com.autolink.diminteraction` | `DIMKeyService`, `DIMMediaInteractioncService`, `DIMNaviInteractioncService`, `DIMAppDockService` | service | приборная панель (DIM) |
| `com.kotei.webserver` | `CoreService` | service | AndServer HTTP (веб-пульт `/user/login`, `index.html`) |
| `com.kotei.psdbluetooth` | `PsdBluetoothService` | service | BT пассажирского экрана |
| `com.kotei.trackball` | `TrackBallService` | service | трекбол/тач |
| `com.geely.push` | `PushService`, `PushContentProvider` | service/provider | push и облачные сообщения |
| `com.geely.theme` | `ThemeService` | service | темы |
| `com.geely.usbservice` | `UsbService` | service | USB-медиа |
| `com.geely.vrmiddlewareservice` | `VrMiddleWareService` | service | VR/голосовой посредник |
| `com.geely.radio.service` | `RadioService` | service | радио |
| `com.geely.btservice` | `BluetoothService` | service | BT-медиа |
| `com.geely.cpaaservice` | `CPAAService` | service | CarPlay/Android Auto мост |
| `com.geely.energymanagement` | `GlyChargingService` | service | энергия/зарядка |
| `com.geely.gallery` | `SearchProvider` | provider | поиск по галерее |
| `com.geely.mediacenterservice` | `MainService`, `MediaCenterReceiver` | service/receiver | медиацентр |
| `com.geely.inputservice` | `InputService` | service | ввод (кнопки руля) |
| `com.geely.dimservice` | `DimService` | service | приборная панель |
| `com.geely.screengestureservice` | `GestureService` | service | жесты экрана |
| `com.geely.settings` | `SettingSearchProvider` | provider | поиск настроек |
| `com.iflytek.cutefly.speechclient.hmi` | `SpeechClientService` | service | голосовой ассистент iFlytek |
| `com.iflytek.autofly.avatar` | `AvatarService`, `OperatorMallAidl` | service | аватар/магазин |
| `com.igrs.autolink` | `RaopServer`, `ScreenRecordService`, `KeepOnIosService` | service | AirPlay/запись экрана |
| `com.ssyw.drservice` | `DrService` | service | dead reckoning (GNSS) |
| `com.autolink.engineermode` | `MainActivity` | activity | инженерное меню |
| `ecarx.controlboard` | `QSFragment` | service | control board |

Полный машиночитаемый список — `cityray.json` → `apis[exported.components].items`, таблица для Excel — `exported-components.csv`.

Сырые дампы с устройства (props, packages, services, car_service, camera, sensors, features, wm, df, uname) лежат в `raw/`.

## 2.6 Локальные сетевые интерфейсы

| Порт | UID | Что |
|---|---|---|
| `18888/tcp` (0.0.0.0) | 1000 | неизвестный системный сервис, не HTTP |
| `60002/tcp` (192.168.118.1) | 1000 | неизвестный системный сервис |
| `34479/tcp` (192.168.118.1) | 1041 | Bosch HAL IPC (`com.bosch.cm.hal.audiotuning_server`) |
| `adbd` (`/dev/socket/adbd`) | — | ADB-демон запущен, TCP 5555 закрыт |
| WebServer (`com.kotei.webserver`) | — | AndServer HTTP-пульт, запускается по требованию |
