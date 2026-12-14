# Наушники на ГУ Geely Cityray: отчёт по задаче

Дата: 11.12.2026. Устройство: Geely Cityray G426_J1 (Android 11, AAOS-гость в QVM).
Задача: слушать YouTube, играющий на ГУ, в Bluetooth/проводных наушниках.

## Итог коротко

- **Bluetooth-наушники напрямую от ГУ — невозможно**: в ГУ включён только профиль **A2dpSink**
  (ГУ принимает звук от телефона) и **HeadsetClient (HFP)** для звонков. Профиля **A2dpSource**
  (передача звука с ГУ) нет — ни в `dumpsys bluetooth_manager`, ни в списке сервисов.
- Схема «наушники к телефону + телефон к ГУ» технически работает (multipoint), но **звук с ГУ в телефон
  не идёт**: канал «телефон → ГУ» односторонний (HFP-звонки + A2DP-музыка *в* ГУ). Обратного канала нет.
- **USB-наушники** (EPOS PC 8 USB через USB-C-хаб) удалось довести до уровня «Android видит
  аудиоустройство»: создаётся ALSA-карта, в аудиополитике появляются порты `USB Headset Out`,
  в `dumpsys audio` — `usb_headset`.
- Но **YouTube всё равно играет через колонки авто**: AAOS `CarAudioService` маршрутизирует все
  медиа-контексты на шину `bus0_media_out` по `/vendor/etc/car_audio_configuration.xml`,
  а USB-наушники не входят ни в одну аудио-зону. В AAOS 11 USB-устройства не поддерживаются
  как устройства зоны — это не переключается настройкой.

## 1. Исходные данные

- Bluetooth-профили ГУ: `A2dpSinkService`, `HeadsetClientService`, `AvrcpControllerService`,
  `PbapClientService`, `HidHostService`, `HidDeviceService`, `PanService`, `BluetoothOppService`.
  **A2dpSource отсутствует.**
- К ГУ по Bluetooth подключён телефон `kato` (A2DP Sink + HFP + AVRCP + PBAP) — то есть телефон
  отдаёт музыку в ГУ, а не наоборот.
- Аудиополитика ГУ (`/vendor/etc/audio_policy_configuration.xml`) содержала USB-модуль **только
  с аксессуарным выходом** (`AUDIO_DEVICE_OUT_USB_ACCESSORY`, тег «USB Host Out»); портов
  `USB Device Out` / `USB Headset Out` не было (файл `usb_audio_policy_configuration.xml`
  с ними в vendor лежит, но в активную конфигурацию не включён).

## 2. Что проверялось и что получилось

### 2.1 USB-хаб и флешка

- Хаб USB-C (2× USB-A 3.0, HDMI, SD/microSD, 2× USB-C) подключён к порту ГУ.
- Пока в инженерном меню был включён **«Режим ADB»**, флешка/хаб не определялись:
  порт работал в device-режиме. После выключения режима ADB **хаб и флешка стали видны**
  (`dumpsys usb`: `host_connected=true`, devices list).
- Вывод: для USB-периферии режим ADB на этом ГУ нужно выключать.

### 2.2 Наушники

- В хаб подключена гарнитура **EPOS PC 8 USB** (`USB\VID_1395&PID_00B0`, DSEA A/S) — USB-аудио + HID.
- USB-дерево: `3-1` (хаб), `3-1.2` (EPOS), `3-1.5` (USB-LAN), `3-1.1` (USB2.0 Device).
- Ядро видит аудиоинтерфейс (`class=1`), но `snd-usb-audio` часто падал при probe:
  `usb 3-1.2: cannot create card instance 0` / `probe failed with error -12` (ENOMEM).
- При освобождении памяти (принудительное закрытие камеры/панорамы/GSettings и др.) и повторном
  `bind` карта создавалась:
  `card 2 [USB]: USB-Audio - EPOS PC 8 USB` (`/proc/asound/cards`).

### 2.3 Патч аудиополитики

- Сделана копия `/vendor/etc/audio_policy_configuration.xml`, в модуль `usb` добавлены
  `usb_device output/input`, порты `USB Device Out`, `USB Headset Out`, `USB Device In`,
  `USB Headset In` и маршруты.
- Файл подменён через **bind-mount** (vendor read-only, dm-verity enforcing), `audioserver`
  перезапущен. В `dumpsys media.audio_policy` появились нужные порты, в `dumpsys media.audio_flinger`
  — «USB audio module» с профилем `card:2, device:0 - OUT`.
- В `dumpsys audio` появились `Devices: usb_headset`.

### 2.4 Почему звук всё равно в колонках

- `dumpsys car_service --services CarAudioService`: зона `primary zone:0`, контексты
  `MUSIC`, `PSD`, `CP_MEDIA`, `AAUTO_MEDIA` привязаны к **`bus0_media_out`**, навигация —
  `bus1_navigation_out` и т.д. (файл `/vendor/etc/car_audio_configuration.xml`).
- Все активные выходные потоки AudioFlinger: `Output devices: 0x1000000 (AUDIO_DEVICE_OUT_BUS)`.
  USB-потоков нет.
- В AAOS 11 устройства аудио-зон — статические bus-устройства; USB-наушники в зону не добавляются.
  Поэтому `USAGE_MEDIA` (YouTube) уходит на шину авто, несмотря на подключённый `usb_headset`.

## 3. Варианты решения (по убыванию практичности)

1. **YouTube на телефоне.** Наушники к телефону (A2DP), телефон к ГУ (HFP для звонков).
   Работает без модификаций; большой экран ГУ не задействован.
2. **Плеер с выбором устройства вывода.** Приложение, которое делает
   `AudioTrack.setPreferredDevice(usbDevice)`, может вывести звук в USB-наушники даже в AAOS.
   YouTube так не умеет; нужен сторонний плеер с выбором USB-устройства (например, mpv с
   `--audio-device`, если найдётся сборка).
3. **Глубокая правка CarAudioService/зон.** Подменить `car_audio_configuration.xml` и перезапустить
   CarService теоретически можно, но в AAOS 11 USB-устройство в зону не добавить; высокий риск
   сломать штатный звук. Не рекомендую.
4. **Bluetooth-трансмиттер** — некуда подключить: у ГУ нет AUX/3.5 мм выхода, а USB-аудио
   упирается в ту же маршрутизацию AAOS.

## 4. Текущее состояние и откат

- Патч аудиополитики и bind ALSA-карты — **временные**: живут до перезагрузки.
  После ребута ГУ вернётся к штатному поведению (USB-аудио снова не активно).
- Штатный звук авто не затронут: все медиа-потоки по-прежнему идут на `bus0_media_out`.
- Откатить вручную (без ребута): `umount /vendor/etc/audio_policy_configuration.xml`,
  `stop audioserver; start audioserver`.
- Файлы патча: `/data/local/tmp/apc_usb.xml` (изменённая политика), копия оригинала —
  в рабочей папке DSH.

## 5. Полезные факты для будущего

- Выключенный «Режим ADB» обязателен для работы USB-хаба/флешек.
- `snd-usb-audio` на этом ядре нестабилен: при probe возможен ENOMEM; помогает освобождение
  памяти и повторный `bind` интерфейса
  (`echo 3-1.2:1.0 > /sys/bus/usb/drivers/snd-usb-audio/bind`).
- Аудиополитика и car audio config — read-only (`/vendor`, dm-verity); изменения только
  bind-mount'ом на время сеанса.
- Для медиа в USB-наушниках нужен либо плеер с `setPreferredDevice`, либо изменение модели
  маршрутизации AAOS (не на уровне настроек).

## 6. Вывод

Задача «YouTube с ГУ в наушники» на этом ГУ **штатно не решается**: Bluetooth-передачи с ГУ нет,
а USB-аудио хотя и распознаётся, но AAOS-маршрутизация отправляет медиа на шину автомобиля.
Практичный путь — слушать YouTube на телефоне; для USB-наушников нужен плеер с выбором вывода
или глубокая модификация аудио-зон (не рекомендуется).
