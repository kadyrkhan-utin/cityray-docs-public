# Параметры устройства: ГУ Geely Cityray (G426_J1)

Документ для разработки под головное устройство (ГУ) Geely Cityray на ноутбуке.
Снято с самого устройства 07.12.2026 (DSHBox на ГУ) + сверено с открытыми источниками.
Машиночитаемая версия: `device_profile.json` (рядом с этим файлом).

---

## 1. Идентификация

| Параметр | Значение |
|---|---|
| Автомобиль | Geely Cityray / Boyue Cool, платформа **G426** |
| Модель ГУ (Android) | **G426_J1** |
| Производитель | **QTI** (Qualcomm Technologies, Inc.) |
| Платформа | **Android Automotive (AAOS)** в виртуализации **QVM** (гость Android под QNX-хостом) |
| Версия Android | **11**, API **30** |
| Ядро | `5.4.86-qgki-debug-gbc0473b5be02-dirty`, сборка 11.05.2025 |
| Версия OneOS-сервисов | `1.0.20250508G(19b)` |
| Локаль | `ru-RU`, часовой пояс `Asia/Oral` |
| Google Play Services | **нет** (используется microG: `app.revanced.android.gms`) |

---

## 2. Железо

| Параметр | Значение |
|---|---|
| SoC | Qualcomm Snapdragon 855/860 (семейство SM8150) |
| Ядра | 8: 4× Cortex-A76 (0x804) + 4× Cortex-A55 (0x805); контейнер видит 6 |
| Архитектура | ARMv8-A, 64-bit |
| ABI | **arm64-v8a** (основной), `armeabi-v7a`, `armeabi` — в системе есть и 64-, и 32-битные библиотеки (508 / 404) |
| RAM | **10,06 GiB** (10 ГБ), swap 4 GiB |
| Накопитель | флеш **128 ГБ** (заявлено), userdata 58 ГБ, свободно ~36 ГБ |
| Экран | **1440 × 1920 px**, **портрет** |
| Плотность | **164 dpi** (runtime) → ≈ **1405 × 1873 dp**, `sw ≈ 1405dp` (large/tablet) |
| Диагональ | ≈ 13.2″ (для модели), физическая плотность ≈ 182 dpi |
| Ввод | тачскрин (QVM virtio-input), клавиатура (QVM virtio-input) |
| Сеть | Wi-Fi (`wlan0`), Ethernet (feature), Bluetooth; broadcast radio |
| GNSS | `DeadReckoningService` (навигация/гироскоп) |
| Аудио | Bosch HAL audio tuning (`com.bosch.cm.hal.audiotuning_server`), DSP |

Примечание: Android работает как гость в QVM, поэтому часть «железа» доступна только через
вендорные сервисы QNX, а не напрямую через Linux-драйверы.

---

## 3. Программный стек и API

### 3.1 Android Automotive (AAOS)
- Присутствует `android.hardware.type.automotive`, `android.car.jar`, `CarService` (`com.android.car`, v11),
  `ECarXCarService` (`com.ecarx.car`).
- Разрешения `android.car.permission.*`: в основном `signature|privileged` (0x12), часть — `normal` (0x01).
  Обычному APK `CarPropertyManager` и климат/двери/окна недоступны.
- Для AAOS-приложений учитывайте `CarUxRestrictions` (ограничения UI в движении) и «distraction optimized»
  требования; для сайдлоада они не блокируют установку, но влияют на поведение.

### 3.2 OneOS API (Geely)
- Сервис: `com.geely.service.oneosapi.OneOSApiService` — `exported`, `persistent`, `sharedUserId=android.uid.system`.
- AIDL: `IServiceManager`, `IServiceManagerCallback`, `device.IDevice`, `mediacenter.IMediaCenter`,
  `mediacenter.ICarSpeedManager`, `input.IInputManager`, `gesture.IGestureManager`,
  `appstore.IAppStoreInterface`, `camera.ICameraInterface`, `linkmanager.ILinkManager`.
- Авторизация: **белый список пакетов** (`media_hmi_package`, `vr_service_package`), иначе
  `RemoteException: "No Authorization to getService …"`. Стороннему APK путь закрыт.

### 3.3 eCarX GKUI OpenAPI
- `ecarx-gkui-openapi-impl.jar`: `ECarXAPIBase`, `IServiceManager`, `openapi.IDevice`, `openapi.IPolicy`,
  `bt.BtAPI`, `havc.HavcAPI`, `evs.EvsAPI`, `dvr.DVRAPI`, `navi.NaviAPI`, `push.PushAPI`,
  `policy.StateAPI`, `pki.PKIAPI`.
- Доступ через `IPolicy`/PKI (политика/сертификат), обычному APK недоступен.

### 3.4 Установленные пакеты
45 системных в `/system/app`, 41 в `/system/priv-app`, всего 80 записей `pkg.query` (77 уникальных пакетов).
Полный список — в `device_profile.json` (поле `packages`) и в приложении ниже.

---

## 4. Что это значит для программы на ноутбуке

### 4.1 Параметры сборки (Android Studio / Gradle)

```gradle
android {
    namespace "com.example.cityrayapp"
    compileSdk 30            // можно 32–33, но платформа API 30
    defaultConfig {
        applicationId "com.example.cityrayapp"
        minSdk 28            // вендорные приложения: 26–30
        targetSdk 30
        versionCode 1
        versionName "1.0"
    }
    buildTypes { release { minifyEnabled false } }
    // ABI: при наличии нативных библиотек — arm64-v8a (и armeabi-v7a при необходимости)
}
```

```xml
<uses-feature android:name="android.hardware.type.automotive" android:required="true" />
```

### 4.2 Экран и верстка
- Портретная ориентация, 1440×1920, `sw≈1405dp` → ресурсы `values-sw720dp`, `values-sw1000dp`.
- Крупные размеры: интерфейс рассчитан на расстояние вытянутой руки водителя; тач-цели ≥ 48dp.
- Проверяйте на реальном ГУ: эмулятор с такой плотностью (164 dpi, портрет) подойдёт для черновика.

### 4.3 Установка и подпись
- APK подписывается вашим ключом; установка: **GStore** (`ru.mehanik88.gmarket`), «Файловый менеджер +»,
  либо ADB после включения отладки.
- Системные пакеты заменить нельзя; подпись платформы Geely недоступна → привилегированные API закрыты.
- Приложения из сторонних источников могут не показываться в штатном лончере; в сообществе для этого
  используют установщик, обходящий фильтр приложений, и GLauncher/AtlasLauncher.

### 4.4 Ограничения, о которых стоит помнить
- **ADB выключен**; включается через инженерное меню (`*#32279` + QR/6-значный код) и слетает после
  перезагрузки. Другие способы — из сообщества (SystemMonitor/установщики).
- **Root нет**: `su` требует пароль, Magisk отсутствует.
- **Нет Google Play Services** — не используйте GMS, Firebase, Play Billing; push — через свои каналы.
- OneOS/eCarX/Android Car API требуют подписи/whitelist/привилегий.
- OTA-обновления могут менять поведение и закрывать лазейки.

---

## 5. Полезные точки входа (проверено статически)

| Компонент | Пакет | Тип |
|---|---|---|
| `content://com.geely.hvac` | `com.geely.hvac` | ContentProvider, exported, без permission (open/close/getVisibility панели климата) |
| `LifeControlService` | `com.geely.lifeControl` | exported service |
| `VehicleWindowService`, `VarientService` | `com.autolink.miscservice` | exported services |
| `DiagnosticService` | `com.autolink.diagnosticservice` | exported service |
| `OTAService`, `OTAFdbusService` | `com.autolink.otaservice` | exported services |
| `CoreService` | `com.kotei.webserver` | exported service (AndServer HTTP-пульт) |
| `PushService`, `PushContentProvider` | `com.geely.push` | push/облако |
| `MainActivity` | `com.autolink.engineermode` | инженерное меню |

Это потенциальные каналы интеграции, но часть проверяет вызывающего внутри — тестируйте.

---

## 6. Приложение: установленные пакеты (80 записей, 77 уникальных)

```text
com.android.contacts            Контакты
com.android.launcher3           Launcher3 (+ алиасы «Мобильная связь», «Глобальный поиск»)
com.autolink.engineermode       Инженерный режим
com.geely.push                  PushService
com.igrs.autolink               AutoDo
app.revanced.android.youtube    YouTube ReVanced
com.android.settings            Настройки
com.atnsoft.calculator          Калькулятор
com.yandex.browser              Яндекс Браузер
com.yandex.browser.corp         Яндекс Браузер
ru.dublgis.dgismobile           2ГИС
com.ecarx.parking               Обзор 360
com.ecarx.xcapa                 自动泊车
com.geely.dimservice            DimService
com.geely.gallery               Галерея
com.geely.hvac                  A/C
com.geely.oneosphone            Телефон
com.geely.screengestureservice  XCGestureService
com.geely.settings              Настройки
com.geely.smartpilot            Интелл. ассистенты водителя
com.geely.theme                 主题商城
com.tencent.wecarflow           Медиа
org.chromium.webview_shell      WebView Browser Tester
air.StrelkaHUDFREE              HUD Speed
app.revanced.android.apps.youtube.music  YT Music ReVanced
app.revanced.android.gms        Настройки microG
app.svodly                      Свод.ли
com.accessibilitymanager        Подпиратель Pro
com.aleksan.button              Button
com.alphainventor.filemanager   Файловый менеджер +
com.archive_manager             Архиватор ZIP и RAR
com.arlosoft.macrodroid         MacroDroid
com.arlosoft.macrodroid.helper  MD Helper
com.cprextract.rarzip           Unzip Rar
com.dashboard.ru                GVision
com.deepseek.chat               DeepSeek
com.drchernj.dayscalculator     Калькулятор дат
com.drive2                      DRIVE2
com.dshbox.app                  DSHBox
com.dtech.datecalculator        Счетчик дней
com.frack.xeq                   Эквалайзер
com.geely.atlaslauncher         AtlasLauncher
com.geely.boyue.widgets         My Geely Widgets
com.loudtalks                   Zello
com.mmwtl.atlasappwidget        Atlas App Widget
com.mmwtl.atlasclimatewidget    Atlas Climate Widget
com.mmwtl.atlasmediawidget      Atlas Media Widget
com.ovz.carscanner.rustore      Car Scanner
com.salat.gbinder               GInputBridge / GLauncher
com.salat.gsplit                GSplit
com.salat.passengerseat         Atlas • Пассажирское кресло
com.spywer.seatsettings         Seat Settings
com.termoneplus                 Терминал
dezz.gnssshare.client           GPS клиент
dezz.status.widget              Виджет информации
dezz.stealth                    Сервисный режим
ilko.soft.datecalculator        Date calculator
io.github.romanvht.byedpi       ByeByeDPI
mobi.zona                       Zona
org.jarvis                      Jarvis
org.telegram.messenger.web      Telegram
polis.app.stopwatch             Секундомер
ru.Tkachuk.MyCar                Моя машина
ru.climator                     Climator
ru.fmplay                       FMPLAY
ru.kinopoisk                    Кинопоиск
ru.mehanik88.cityraysettings    GSettings
ru.mehanik88.gmarket            GStore
ru.rutube.app                   RUTUBE
ru.vk.store                     RuStore
ru.yandex.androidkeyboard       Яндекс Клавиатура
ru.yandex.music                 Я.Музыка
ru.yandex.weatherplugin         Я.Погода
ru.yandex.yandexnavi            Навигатор
tts.smartvoice                  SmartVoice
vladimirus.team.risovalka       Рисуем Пальцем
```

---

## 7. Источники

- Данные с самого ГУ (DSHBox, 07.12.2026): `pkg.query`, `device.status`, `/proc`, `/system` (APK, манифесты, dex).
- Сообщество: 4PDA, тема «ГУ Geely Cityray / Boyue Cool (G426)»; [NEVPedia: установка приложений на Cityray](https://nevpedia.com/en/geely/cityray/cityray-install-apps); [GeelyCityray-AppInstaller](https://github.com/MoskowKapik/GeelyCityray-AppInstaller).
