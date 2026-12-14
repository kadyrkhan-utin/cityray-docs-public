# Приборная панель (кластер): как устроена и как с ней взаимодействовать

На Geely Cityray (G426_J1) приборная панель — это **отдельный QNX-кластер (Atlas HMI)**, а не
Android-экран. Android-гость общается с QNX по внутренней сети (`192.168.118.1` ↔ `192.168.118.2`).
Это важно понимать: обычное Android-приложение не может просто «нарисовать» что-то на приборке.

## Штатные пути интеграции

### 1. Vendor DIM (`com.autolink.diminteraction`)

DIM — Driver Information Module, штатный мост «ГУ → приборка» для медиа, навигации, звонков и дока.

- Пакет: `com.autolink.diminteraction` (привилегированный системный).
- Сервисы (exported): `DIMMediaInteractioncService`, `DIMPhoneCallInteractioncService`,
  `DIMNaviInteractioncService`, `DIMAppDockService`, `DIMKeyService`.
- AIDL-интерфейсы: `IDIMKey`, `IDIMKeyCallback`, `IDIMAppDock`, `IUrlInterface`, `ITrackBallInterface`.
- Внутри используются FDBus-адреса вида `svc://com.autolink.cluster_ivi.interaction`,
  `svc://com.autolink.cluster_ivi.avm`, `svc://com.autolink.cluster_ivi.dock`.

Сервисы экспортированы, то есть стороннее приложение может попробовать прибиндиться и передавать
данные штатным интерфейсам (медиа — трек/обложка/состояние, навигация — манёвр/расстояние, звонок,
элементы дока). Но:

- интерфейсы не документированы, AIDL придётся извлечь из APK и проверить на устройстве;
- часть методов может проверять пакет/подпись вызывающего;
- это не официальный SDK — поведение может измениться после OTA.

Это наиболее «безопасный» путь для сторонней программы: он не трогает загрузку кластера.

### 2. Android Automotive Cluster API

- `android.car.cluster.CarInstrumentClusterManager` — `startClusterActivity()`, `ClusterActivityState`.
- Требует `android.car.permission.CAR_INSTRUMENT_CLUSTER_CONTROL` и `CAR_DISPLAY_IN_CLUSTER`
  (signature|privileged).
- Пример системного приложения — `DirectRenderingCluster` (`android.car.cluster`).
- Обычному APK недоступно: нужна подпись платформы/преинсталляция.

## Что это значит для стороннего разработчика

1. Если задача — вывести медиа/навигацию/звонки на приборку, начните с **DIM**: проверьте
   `dumpsys activity services com.autolink.diminteraction` на своём ГУ и попробуйте прибиндиться
   к нужному сервису из тестового приложения.
2. Если нужен собственный рендер на приборке — в AAOS-варианте это делают только системные
   приложения; для обычного APK это закрыто.
3. Любые вмешательства в загрузку QNX-кластера (скрипты запуска, демоны) — недокументированная
   область, рискованная для автомобиля; в этой публичной документации она не рассматривается.

## Безопасность

Не подменяйте и не скрывайте индикаторы безопасности (ABS, подушки, тормоза, предупреждения).
Экспериментируйте только с информационными/медиа-элементами и только на свой риск.
