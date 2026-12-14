# С чего начать

Документация по головному устройству (ГУ) **Geely Cityray (Boyue Cool G426, модель ГУ G426_J1)**.
Собрана владельцем в декабре 2026. Здесь — краткая точка входа: что это за платформа,
главные выводы и что читать под конкретную задачу.

## Коротко об устройстве

- ГУ: **G426_J1**, экран 1440×1920, плотность 160 dpi (override 164).
- **Android 11 (AAOS)** в гостевой виртуализации **QVM**; рядом работает **QNX** (приборная
  панель и часть аудио/мультимедиа).
- Сборка `RQ3A.211001.001`, `ecarx-userdebug`, `test-keys`; SoC Snapdragon 855/860.
- ~10 ГБ RAM, 128 ГБ флеш; Google Play Services нет — используется **microG**.
- Для отладки на ГУ можно включить **ADB** (в инженерном меню; USB и wireless debugging).

## Главные выводы

1. **Большинство системных API закрыто для сторонних APK.** `oneOS_ApiService`
   (OpenAPI Geely/eCarX), `ECarXCarService`, `CarService` требуют подписи/привилегий.
   Стороннему приложению доступны отдельные content-provider'ы и exported-сервисы
   (см. `API_Cityray_Report.md`, `exported-components.csv`).
2. **Приборная панель — отдельный QNX-кластер (Atlas HMI).** Штатные пути интеграции:
   vendor DIM (`com.autolink.diminteraction`) и Android Automotive Cluster API
   (`CarInstrumentClusterManager`), но второй доступен только системным приложениям.
   Подробно — `CLUSTER.md`.
3. **Аудио.** ГУ умеет принимать Bluetooth-музыку (A2DP Sink) и работать как гарнитура
   для звонков (HFP), но **не умеет отдавать звук на Bluetooth-наушники** (нет A2DP Source).
   USB-наушники распознаются как аудиоустройство, однако AAOS-маршрутизация отправляет
   медиа на шину автомобиля. Разбор — `Headphones_Audio_Report.md`.
4. **Платформа QVM/QNX** объясняет, почему часть данных живёт в QNX: Android-гость
   общается с ним по внутренней сети и через FDBus-сервисы.

## Что читать под задачу

| Задача | Файлы |
|---|---|
| Параметры, сборка, железо | `DEVICE_PROFILE.md`, `device_profile.json`, `PARAMS_AND_API.md` |
| Какие API доступны | `API_Cityray_Report.md`, `PARAMS_AND_API.md`, `examples.md` |
| Приборная панель | `CLUSTER.md` |
| Аудио и наушники | `Headphones_Audio_Report.md` |
| Своё лицензирование | `Licensing_System_Guide.md` |
| Пакеты и компоненты | `packages.csv`, `exported-components.csv`, `cityray.json` |
| Собрать своё приложение | `build.gradle.kts`, `AndroidManifest.example.xml`, `examples.md` |

## Глоссарий

- **ГУ** — головное устройство (экран в торпедо).
- **AAOS** — Android Automotive OS.
- **QVM / QNX** — гипервизор Qualcomm и бортовая ОС QNX (на ней приборка/часть аудио).
- **AIDL** — интерфейс межпроцессного взаимодействия Android.
- **FDBus** — шина обмена Android↔QNX.
- **DIM** — Driver Information Module, `com.autolink.diminteraction`: штатный мост на приборку.
- **A2DP / Sink / Source** — Bluetooth-профиль музыки: sink принимает, source отдаёт.
- **HFP** — профиль телефонных звонков.
- **microG** — открытая замена Google Play Services.
- **ADB** — Android Debug Bridge, отладка по USB/сети.

## Как помочь проекту

- Присылайте уточнения по другим версиям прошивки и найденным контрактам API.
- Не добавляйте персональные данные (VIN, серийники, логи с идентификаторами).
- Материалы — **CC BY-SA 4.0** (см. `LICENSE`).
