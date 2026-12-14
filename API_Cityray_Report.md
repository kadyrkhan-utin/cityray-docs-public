# Geely Cityray (G426_J1): изучение головного устройства и его API

Дата: 2026-12-07 · Устройство: ГУ Geely Cityray / Boyue Cool (G426), прошивка OneOS
Метод: прямой осмотр устройства через DSHBox (Android-пакеты, манифесты, dex-код, сеть) + сверка с открытыми источниками сообщества.

---

## 1. Короткий ответ

**Да, подключаться к API этого ГУ технически можно, но публичного документированного API у него нет.**
Есть четыре разных «API», и доступ к ним устроен по-разному:

| Уровень | Что это | Доступ для стороннего разработчика |
|---|---|---|
| **OneOS OpenAPI** (`com.geely.lib.oneosapi`) | Внутренний AIDL-API Geely: Device, MediaCenter, Input, Gesture, CarSpeed, AppStore, Camera, LinkManager и т.д. | ❌ Закрыт: сервис-system-uid + авторизация по белому списку пакетов |
| **eCarX GKUI OpenAPI** (`com.ecarx.sdk.*`) | SDK платформы eCarX: BtAPI, HavcAPI (климат!), EvsAPI, DvrAPI, NaviAPI, PushAPI, StateAPI | ❌ Закрыт через `IPolicy` (проверка прав) |
| **Android Car API** (`android.car.*`) | Штатный автомобильный API Android: свойства авто, климат, двери и т.п. | ❌ Нужны `android.car.permission.*` уровня signature/privileged |
| **Экспортированные компоненты + ADB** | Открытые `content://`, bound-сервисы, broadcast'ы вендорских приложений; полный shell через ADB | ✅ Частично; ADB даёт полный доступ |
| **Облако Geely (GKUI)** | Серверный API аккаунта Geely: данные авто, удалённое управление | ⚠️ Неофициально (reverse-engineering), нужен Geely ID |

Практический вывод: **рабочий путь — ADB** (включается через инженерное меню, после перезагрузки слетает), **либо своё приложение**, дергающее экспортированные компоненты. Внутренние SDK без подписи/whitelist недоступны.

---

## 2. Что за устройство (факты, снятые с самого ГУ)

| Параметр | Значение |
|---|---|
| Модель | `G426_J1` (Geely Cityray / Boyue Cool G426) |
| Производитель | `QTI` (Qualcomm) |
| Android | 11 (SDK 30) |
| Экран | 1440×1920 |
| Язык | ru |
| Платформа | OneOS (Geely) + eCarX + AutoLink |
| Версия OneOS-сервисов | 1.0.20250508G(19b) |
| Установлено приложений | 80 |
| Shizuku | не запущен / не авторизован |
| Shell-доступ DSHBox | `sys.shell` — DENIED (manual only) |

Системный стек: 45 системных приложений в `/system/app` + 41 в `/system/priv-app`, включая `oneOS_ApiService`, `oneOS_Hvac`, `oneOS_MediaCenter`, `oneOS_InputService`, `ECarXCarService`, `CarService`, `WebServer`, `DiagnosticService`, `OTAService`, `LifeControlService`, `DIMInteraction` и др.

Из пользовательского «тюнинга» установлены: MacroDroid, GInputBridge/GLauncher/GSplit (salat), GSettings/GStore (mehanik88), Car Scanner, Terminal, Zello, HUD Speed, YouTube ReVanced и др. — то есть устройство уже живёт в экосистеме кастомных интеграций.

---

## 3. API №1 — OneOS OpenAPI (внутренний API Geely)

**Сервис:** `com.geely.service.oneosapi.OneOSApiService`
- `exported="true"`, `persistent="true"`, `sharedUserId="android.uid.system"` — работает от системного uid.
- AIDL: `com.geely.lib.oneosapi.IServiceManager` + `IServiceManagerCallback`.
- В SDK (в dex системных приложений) видны интерфейсы:
  - `device.IDevice`
  - `mediacenter.IMediaCenter`, `ICarSpeedManager`, `IHeartbeatPacket`
  - `input.IInputManager`, `IInputListener`
  - `gesture.IGestureManager`, `IGestureEventNotifyCallback`
  - `appstore.IAppStoreInterface`, `IAppStoreSearchCallback`, `IAppStoreTaskCallback`
  - `camera.ICameraInterface`, `linkmanager.ILinkManager`

**Модель авторизации** (подтверждено дизассемблированием `oneOS_ApiService.dex`):
- При `getService` сервис проверяет вызывающего и при отказе кидает `RemoteException`:
  `"No Authorization to getService [%s] for [%s]"`.
- Список разрешённых держится в `d/a` — `List.contains(...)`; в коде фигурируют ключи `media_hmi_package`, `vr_service_package` (значения подставляются из системных настроек/свойств).
- То есть API выдан **конкретным системным пакетам**, а не всем желающим.

**Вывод:** стороннее приложение «из коробки» к OneOS API не подключится. Это внутренний API для штатных приложений OneOS.

---

## 4. API №2 — eCarX GKUI OpenAPI

В `/system/framework` лежат:
- `ecarx-gkui-openapi-impl.jar` (+ `boot-ecarx-gkui-openapi-impl.vdex`)
- `ecarx.adaptapi.jar`, `ecarx.car.jar`, `ecarx-carservice-starter.jar`
- `vendor.autolink.hardware.ipcp-V1.0-java.jar` (Autolink IPC)

Классы eCarX SDK: `ECarXAPIBase`, `IServiceManager`, `openapi.IDevice/IPolicy/IBt`, `bt.BtAPI` (HFP/A2DP/AVRCP), `havc.HavcAPI` (климат!), `evs.EvsAPI` (камеры 360), `dvr.DVRAPI`, `navi.NaviAPI`, `push.PushAPI`, `policy.StateAPI`, `pki.PKIAPI`.

Наличие `IPolicy`/`PKIAPI` говорит о том, что доступ к API выдаётся по политике/сертификату, а не всем приложениям.

---

## 5. API №3 — Android Car API

- `android.car.jar`, `car-frameworks-service.jar`, `CarService.apk`, `ECarXCarService.apk`, `ExperimentalCarService.apk`.
- Даёт `CarPropertyManager` (скорость, климат, двери, свет и т.п.) — но только приложениям с `android.car.permission.*` (signature|privileged).
- Для обычного APK эти права недоступны.

---

## 6. API №4 — экспортированные компоненты (потенциально доступны)

Статический анализ манифестов всех системных APK показал десятки **exported**-компонентов **без `android:permission`**. Наиболее интересные:

| Приложение | Компонент | Что даёт |
|---|---|---|
| `com.geely.hvac` | `content://com.geely.hvac` (HvacCommunicateContentProvider) | Управление видимостью панели климата: URI `hvac/query`, проекции `open`/`close`/`getVisibility` (подтверждено дизассемблером) |
| `com.geely.lifeControl` | `LifeControlService` (action `android.intent.action.LIFECONTROL_SERVICE`) | Сервис «жизни» ГУ |
| `com.autolink.miscservice` | `VehicleWindowService`, `VarientService`, `KeystoreService`, `NetMonitorService` | Окна/варианты/ключи |
| `com.autolink.diagnosticservice` | `DiagnosticService` | Диагностика |
| `com.autolink.otaservice` | `OTAService`, `TemplateOTAService`, `OTAFdbusService` | OTA |
| `com.autolink.carproxyservice` | `CarProxyService` | Прокси автомобильных API |
| `com.autolink.dcm` | `DeviceConnectService` | Подключение устройства (вероятно, к телефону) |
| `com.kotei.webserver` | `CoreService` (action `com.kotei.webserver.CoreService`) | HTTP-сервер (см. п.7) |
| `com.geely.push` | `PushService`, `PushContentProvider` | Push/облако |
| `com.autolink.engineermode` | `MainActivity` | Инженерное меню (ADB и пр.) |
| `com.igrs.autolink` | `HidTestActivity`, `TestLeakActivity`, `RaopServer`, `ScreenRecordService` | AirPlay/запись экрана |

⚠️ «Exported без permission» не гарантирует, что вызов пройдёт: внутри может быть проверка `Binder.getCallingUid()`/подписи. Это нужно проверять живыми вызовами (см. п.9).

---

## 7. Сетевые сервисы на самом ГУ (прощупано с устройства)

| Порт | UID | Что это |
|---|---|---|
| `18888/tcp` (0.0.0.0) | 1000 (system) | Неизвестный системный сервис, не HTTP (молчит на GET) |
| `60002/tcp` (192.168.118.1) | 1000 | Неизвестный системный сервис |
| `34479/tcp` (192.168.118.1) | 1041 | Bosch HAL IPC (`com.bosch.cm.hal.audiotuning_server`) — аудиотюнинг, не для интеграций |
| `3080/tcp` (127.0.0.1) | 10065 | Веб-интерфейс DSHBox (этот чат) |
| `adbd` (unix socket) | — | ADB-демон запущен, но TCP 5555 закрыт → отладка выключена |

Дополнительно: `com.kotei.webserver` — это **AndServer** (Java HTTP-сервер). В APK лежит веб-пульт: `assets/web/login.html`, `index.html`, формы `/user/login`, управление медиа/тачем с телефона. Запускается по требованию (сейчас не слушает).

---

## 8. ADB и root

- **ADB сейчас выключен**: TCP 5555/5037 закрыты, wireless debugging не активен.
- **Root**: в контейнере есть `su`, но он просит пароль (Authentication failure); Magisk/`/data/adb` отсутствуют. То есть «из коробки» root нет.
- **Включение ADB (по данным сообщества):** инженерное меню из телефонного приложения кодом `*#32279` → CUSTOMIZATION → ADB → верхний переключатель → QR + 6-символьный код (готовится утилитой GeelyTool на USB-флешке) → подключение по USB-C/Wi-Fi. **ADB отключается после каждой перезагрузки ГУ.**
  Источники: [NEVPedia: установка приложений на Cityray](https://nevpedia.com/en/geely/cityray/cityray-install-apps), [репозиторий GeelyCityray-AppInstaller](https://github.com/MoskowKapik/GeelyCityray-AppInstaller).
- Также в сообществе упоминается `SystemMonitor_oneOS_SystemMonitor.apk`, умеющий включать ADB, и тема 4PDA по ГУ Cityray/Boyue Cool (G426).

---

## 9. Что уже проверено и что осталось проверить

**Проверено (статически/сетью):**
- идентификация устройства и прошивки;
- полный список пакетов (80);
- манифесты всех системных APK: exported-компоненты и их permission;
- AIDL-интерфейсы OneOS и eCarX SDK;
- логика авторизации OneOS API (whitelist);
- схема HVAC content provider (`hvac/query`, `open`/`close`/`getVisibility`);
- веб-пульт AndServer;
- открытые TCP-порты и их владельцы;
- отсутствие включённого ADB и root.

**Не проверено (нужен shell/ADB):**
- реальный вызов `content://com.geely.hvac` и других экспортированных компонентов;
- `am broadcast` по action'ам вендорских приложений;
- `dumpsys car_service`, `service list`, `cmd car_service` (список car-свойств);
- binding к `OneOSApiService` (ожидаемо отказ, но нужно подтвердить);
- работа ADB после включения и стабильность после перезагрузки.

---

## 10. Рекомендуемые пути (по возрастанию сложности)

1. **ADB по Wi-Fi/USB (лучший вариант).** Даёт `am`, `content`, `dumpsys`, `screencap`, установку APK и скрипты интеграции (Home Assistant, автоматизации). Минус — включать вручную, слетает после перезагрузки.
2. **Своё приложение-клиент** для exported-компонентов (HVAC-провайдер и др.). Ставится через ADB/установщик; не требует whitelist, но зависит от внутренних проверок.
3. **Штатные каналы OneOS/eCarX** — только с подписью Geely/whitelist; для стороннего разработчика закрыты (теоретически — патчи/хуки, но это уже модификация прошивки).
4. **Облачный API Geely (GKUI)** — если нужны данные автомобиля и удалённое управление, а не сам экран ГУ: неофициальный reverse-engineered API (логин Geely ID → accessToken/refreshToken → VIN → телеметрия/команды). Пример открытого проекта — ToogeGeely; разбор работы с GKUI-API: [статья](http://mp.weixin.qq.com/s?__biz=Mzg5NjIzMDU2NA==&mid=2247484726&idx=1&sn=1056af29d4cfa72373d92db9705e1149). Требует аккаунт и несёт риски.

---

## 11. Ограничения и риски

- Внутренние API защищены подписью/whitelist — «просто подключиться» к ним нельзя.
- ADB выключен по умолчанию и сбрасывается при перезагрузке; включение — через инженерное меню (сервисная процедура).
- Root под паролем, Magisk нет — глубокие модификации затруднены.
- OTA-обновления могут закрыть найденные лазейки.
- Любые изменения в ГУ — на свой риск: возможны сбои штатных функций (климат, камеры, OTA).

---

## 12. Следующий шаг

Чтобы перейти от статического анализа к живым вызовам, нужен один из вариантов:
- включить ADB на ГУ (инженерное меню) и дать доступ по Wi-Fi/кабелю; **или**
- разрешить DSHBox dangerous-режим + запустить Shizuku (тогда `sys.shell` станет доступен).

После этого можно за один проход:
1. `content query --uri content://com.geely.hvac` — проверка доступа;
2. `am broadcast` по найденным action'ам;
3. `dumpsys car_service` / `service list` — карта car-свойств;
4. попытка bind к `OneOSApiService` и фиксация отказа/успеха;
5. сборка мини-клиента (Python/ADB или APK) под конкретную задачу.
