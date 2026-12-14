# Примеры кода и ADB-команды (Cityray G426_J1)

Всё ниже — черновики для ноутбука. Помеченное ⚠️ не проверено на живом вызове
(на ГУ не было shell/ADB), проверяйте на устройстве.

---

## 1. ADB

### Подключение
ADB включён (USB-отладка + отладка по Wi-Fi). По USB: подключить кабель и `adb devices`
(на экране ГУ подтвердить «Разрешить»). По Wi-Fi: Настройки → Система → Для разработчиков →
Отладка по Wi-Fi → пары `adb pair <ip>:<pair_port> <code>` и `adb connect <ip>:<port>`.
Порты и код меняются при каждом включении отладки по Wi-Fi.

```sh
adb devices
adb shell getprop ro.build.fingerprint
adb shell getprop ro.build.version.security_patch
```

### Данные, которые стоит снять сразу

```sh
# все пакеты с путями к APK
adb shell pm list packages -f > packages-f.txt

# версии и подписи
adb shell dumpsys package > dumpsys-package.txt
adb shell pm list packages -3          # только сторонние
adb shell cmd package resolve-activity --brief com.example.cityray

# сервисы и их интерфейсы
adb shell service list > services.txt
adb shell dumpsys > dumpsys-all.txt

# car-сервис (AAOS): свойства, конфигурация
adb shell dumpsys car_service > car-service.txt
adb shell dumpsys car_service --services CarPropertyService

# медиа/сенсоры/камеры
adb shell dumpsys media.codec > codecs.txt
adb shell dumpsys sensorservice > sensors.txt
adb shell dumpsys media.camera > cameras.txt

# экран
adb shell wm size
adb shell wm density
adb exec-out screencap -p > screen.png
```

### Установка и запуск

```sh
adb install -r app-debug.apk
adb shell am start -n com.example.cityray/.MainActivity
adb shell am force-stop com.example.cityray
adb logcat -s CityrayApp
```

---

## 2. ContentProvider HVAC (`content://com.geely.hvac`)

Провайдер экспортирован без permission. Схема URI — `hvac/query`, проекции
`getVisibility` / `open` / `close` (по дизассемблеру).

```kotlin
// ⚠️ чтение видимости панели климата — наиболее безопасный вызов
val uri = Uri.parse("content://com.geely.hvac/hvac/query")
contentResolver.query(uri, arrayOf("getVisibility"), null, null, null)?.use { c ->
    if (c.moveToFirst()) {
        val visible = c.getLong(0)
        Log.d("HVAC", "panel visible = $visible")
    }
}
```

```kotlin
// ⚠️ open/close — семантика и проверки не проверены
contentResolver.query(
    Uri.parse("content://com.geely.hvac/hvac/query"),
    arrayOf("open"), null, null, null
)?.close()
```

Проверка из ADB:

```sh
adb shell content query --uri content://com.geely.hvac/hvac/query --projection getVisibility
```

---

## 3. Привязка к экспортированному сервису

Пример для `com.geely.lifeControl.LifeControlService` (action `android.intent.action.LIFECONTROL_SERVICE`).
Интерфейс (AIDL) не документирован, поэтому bind без вызова методов:

```kotlin
val intent = Intent("android.intent.action.LIFECONTROL_SERVICE")
    .setPackage("com.geely.lifeControl")
val conn = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
        Log.d("LifeControl", "bound: ${binder?.interfaceDescriptor}")
    }
    override fun onServiceDisconnected(name: ComponentName?) {
        Log.d("LifeControl", "disconnected")
    }
}
bindService(intent, conn, Context.BIND_AUTO_CREATE)
```

`binder.interfaceDescriptor` подскажет реальное имя AIDL-интерфейса — дальше можно
сгенерировать stub по `service list`/`dumpsys`.

То же из ADB:

```sh
adb shell am startservice -a android.intent.action.LIFECONTROL_SERVICE -p com.geely.lifeControl
adb shell dumpsys activity services com.geely.lifeControl
```

---

## 4. Штатные экраны и “инженерка”

```kotlin
// Инженерное меню
startActivity(Intent().apply {
    setClassName("com.autolink.engineermode", "com.autolink.engineermode.MainActivity")
})
```

```sh
adb shell am start -n com.autolink.engineermode/.MainActivity
adb shell am start -n com.geely.hvac/.activity.GlyMainActivity
adb shell am start -n com.geely.settings/.GlySettingsActivity
```

---

## 5. Проверка наличия пакетов и версий

```kotlin
val pm = packageManager
val info = pm.getPackageInfo("com.geely.hvac", 0)
Log.d("PKG", "hvac versionName=${info.versionName}, targetSdk=${info.applicationInfo?.targetSdkVersion}")
```

```sh
adb shell dumpsys package com.geely.hvac | head -40
```

---

## 6. Полезные broadcast’ы (проверять на устройстве ⚠️)

Экспортированные receiver’ы есть у `com.geely.theme` (`ThemeReceiver`),
`com.geely.mediacenterservice` (`MediaCenterReceiver`), `com.geely.radio.service` (`BootReceiver`),
`com.igrs.autolink` (`BootCompleteReceiver`) и др. Action’ы смотрите в
`exported-components.csv` / `cityray.json`; часть receiver’ов защищена permission’ами
(`RECEIVE_BOOT_COMPLETED`, `com.audiocn.karaoke.permission.KEY_BROADCAST_FOCUS` и т.п.).

```sh
adb shell dumpsys package com.geely.theme | grep -A5 Receiver
adb shell am broadcast -a <action> -p <package>
```
