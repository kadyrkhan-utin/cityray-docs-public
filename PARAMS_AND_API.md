# Cityray G426_J1 — параметры планшета и каталог API

Справочник фактов по головному устройству Geely Cityray (G426_J1), снятых с самого устройства.
Без инструкций по сборке — только параметры и API.
Машиночитаемая версия: `cityray_params_api.json` (рядом).

---

# ЧАСТЬ 1. ПАРАМЕТРЫ

## 1.1 Идентификация

| Параметр | Значение |
|---|---|
| Автомобиль | Geely Cityray / Boyue Cool, платформа **G426** |
| Модель ГУ | **G426_J1** |
| Производитель | **QTI** (Qualcomm Technologies, Inc.) |
| Платформа | **Android Automotive (AAOS)** в виртуализации **QVM** (гость Android под QNX-хостом) |
| Android | **11**, API **30** |
| Ядро | `5.4.86-qgki-debug-gbc0473b5be02-dirty`, сборка 11.05.2025 |
| Версия OneOS-сервисов | `1.0.20250508G(19b)` |
| Локаль / TZ | `ru-RU` / `Asia/Oral` |
| Google Play Services | **нет** (microG: `app.revanced.android.gms`) |
| Особенности | `android.hardware.type.automotive`, `ethernet`, `broadcastradio`, `webview` |

## 1.2 Железо

| Параметр | Значение |
|---|---|
| SoC | Qualcomm Snapdragon 855/860 (SM8150) |
| Ядра | 8: 4× Cortex-A76 (0x804) + 4× Cortex-A55 (0x805); в контейнере видно 6 |
| Архитектура | ARMv8-A, 64-bit |
| ABI | **arm64-v8a**, `armeabi-v7a`, `armeabi` (в системе 508 64-битных и 404 32-битных библиотеки) |
| RAM | **10,06 GiB** (10 ГБ), swap 4 GiB |
| Накопитель | флеш **128 ГБ** (заявлено), userdata 58 ГБ, свободно ~36 ГБ |
| Диагональ экрана | ≈ 13.2″ (для модели), физическая плотность ≈ 182 dpi |
| Ввод | тачскрин (QVM virtio-input), клавиатура (QVM virtio-input) |
| Сеть | Wi-Fi (`wlan0`), Ethernet, Bluetooth, broadcast radio |
| GNSS | `DeadReckoningService` |
| Аудио | Bosch HAL audio tuning (`com.bosch.cm.hal.audiotuning_server`), DSP |

## 1.3 Экран

| Параметр | Значение |
|---|---|
| Разрешение | **1440 × 1920 px** |
| Ориентация | **портрет** |
| Плотность (runtime) | **164 dpi** |
| Размер в dp | ≈ **1405 × 1873 dp** |
| smallestWidth | ≈ **1405 dp** (large/tablet) |

## 1.4 Системное ПО

| Параметр | Значение |
|---|---|
| Системных приложений | 45 в `/system/app`, 41 в `/system/priv-app` |
| Всего пакетов | 80 записей `pkg.query` (77 уникальных) |
| Список пакетов | см. `cityray_params_api.json` → `packages` |
| Ключевые системные | `CarService`, `ECarXCarService`, `oneOS_ApiService`, `oneOS_Hvac`, `oneOS_MediaCenter`, `oneOS_InputService`, `WebServer`, `DiagnosticService`, `OTAService`, `LifeControlService`, `DIMInteraction` |

## 1.5 Состояние доступа (параметры, не инструкция)

| Параметр | Значение |
|---|---|
| ADB | выключен (TCP 5555 закрыт); включается инженерным меню `*#32279` + QR/код, слетает после перезагрузки |
| Root | нет (`su` требует пароль, Magisk отсутствует) |
| Shizuku | не запущен |
| Песочница/виртуализация | Android-гость в QVM |

---

# ЧАСТЬ 2. API

## 2.1 Сводка

| API | Тип | Доступность стороннему APK |
|---|---|---|
| **OneOS OpenAPI** (`com.geely.lib.oneosapi`) | AIDL bound service | ❌ белый список пакетов |
| **eCarX GKUI OpenAPI** (`com.ecarx.sdk.*`) | framework SDK | ❌ `IPolicy` + PKI |
| **Android Car API** (`android.car.*`) | CarService | ❌ signature/privileged |
| **Экспортированные компоненты** вендорских приложений | content://, services, receivers | ⚠️ объявлены открытыми; часть проверяет вызывающего внутри |
| **Локальные сетевые интерфейсы** | TCP/unix | ⚠️ требуют разбора протокола |

## 2.2 OneOS OpenAPI

- Сервис: `com.geely.service.oneosapi.OneOSApiService`
- Манифест: `exported=true`, `persistent=true`, `sharedUserId=android.uid.system`
- AIDL:
  - `IServiceManager`, `IServiceManagerCallback`
  - `device.IDevice`
  - `mediacenter.IMediaCenter`, `mediacenter.ICarSpeedManager`, `mediacenter.IHeartbeatPacket`
  - `input.IInputManager`, `input.IInputListener`
  - `gesture.IGestureManager`, `gesture.IGestureEventNotifyCallback`
  - `appstore.IAppStoreInterface`, `appstore.IAppStoreSearchCallback`, `appstore.IAppStoreTaskCallback`
  - `camera.ICameraInterface`, `linkmanager.ILinkManager`
- Авторизация: **белый список пакетов** (`media_hmi_package`, `vr_service_package`); иначе
  `RemoteException: "No Authorization to getService [<service>] for [<caller>]"`.
- Статус: **закрыт** для сторонних приложений.

## 2.3 eCarX GKUI OpenAPI

- Артефакты: `ecarx-gkui-openapi-impl.jar` (+ `boot-ecarx-gkui-openapi-impl.vdex`), `ecarx.adaptapi.jar`, `ecarx.car.jar`.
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
  - `signature|privileged` — остальные 80 (`CONTROL_CAR_CLIMATE`, `CONTROL_CAR_DOORS`, `CONTROL_CAR_WINDOWS`, `CONTROL_CAR_SEATS`, `CAR_MILEAGE`, `CAR_TIRES`, `CAR_DIAGNOSTICS`, `CAR_CONTROL_AUDIO_VOLUME` и т.д.).
- Полный список с protectionLevel — в `cityray_params_api.json` → `apis[android.car].permissions`.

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

Полный перечень — в `cityray_params_api.json` → `apis[exported.components].items`.

## 2.6 Локальные сетевые интерфейсы

| Порт | UID | Что |
|---|---|---|
| `18888/tcp` (0.0.0.0) | 1000 | неизвестный системный сервис, не HTTP |
| `60002/tcp` (192.168.118.1) | 1000 | неизвестный системный сервис |
| `34479/tcp` (192.168.118.1) | 1041 | Bosch HAL IPC (`com.bosch.cm.hal.audiotuning_server`) |
| `adbd` (`/dev/socket/adbd`) | — | ADB-демон запущен, TCP 5555 закрыт |
| WebServer (`com.kotei.webserver`) | — | AndServer HTTP-пульт, запускается по требованию |

---

## Приложение: расположение файлов

- `Download/DSH/cityray_params_api.json` — этот каталог в машиночитаемом виде (параметры + API + 41 компонент + 92 car-разрешения).
- `Download/DSH/DEVICE_PROFILE.md` — предыдущая версия профиля (с рекомендациями по сборке; этот файл её заменяет по части параметров).
- `Download/DSH/API_Cityray_Report.md` — подробный отчёт по исследованию API.
