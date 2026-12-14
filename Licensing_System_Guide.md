# Как построить систему лицензирования для своего приложения

Практическое руководство для своего Android-приложения (ГУ/планшет): ключ установки в Android Keystore,
подписанные запросы к серверу, серверный токен лицензии с EdDSA-подписью, шифрованное локальное
хранение и защита от отката времени. Всё, что нужно, — клиент на Kotlin, сервер (пример на Python)
и несколько решений по инфраструктуре.

> Модель: **лицензия = подписанный сервером токен**, привязанный к установке (ключ в Keystore)
> и к устройству/автомобилю. В APK лежат только публичные ключи. Приватный ключ подписи лицензий
> существует только на сервере.

---

## 1. Компоненты и роли

| Компонент | Где | Что делает |
|---|---|---|
| Ключ установки (EC P-256) | Android Keystore (TEE) | подписывает запросы к серверу; публичная часть регистрируется на сервере |
| Ключ подписи лицензий (Ed25519) | только сервер | подписывает токены лицензий |
| Публичный ключ лицензий | APK (константа) | проверяет токен на клиенте |
| AES-ключ хранилища | Android Keystore | шифрует локальный файл состояния (AES-GCM) |
| Сервер | ваш бэкенд + БД | регистрация устройств, выдача/отзыв лицензий, оплата, check-in |
| Платёжный провайдер | YooKassa / CloudPayments / GetPlatinum | приём оплаты, вебхук об оплате |

Поток:

```
[Установка] --(EC pubkey + deviceId/VIN)--> [Сервер] --(регистрация)--> БД
[Клиент] --(подписанный запрос)--> [Сервер] --(проверка подписи)--> ответ
[Оплата] --> вебхук --> [Сервер] --(EdDSA-токен)--> [Клиент] --(проверка Ed25519)--> доступ
```

---

## 2. Ключи и криптография

### 2.1 Клиент: ключ установки

- Алгоритм: **EC P-256 (secp256r1)**, подпись **SHA256withECDSA**.
- Генерация в AndroidKeyStore, приватный ключ неизвлекаемый (TEE/StrongBox при наличии).
- Alias: `lic_<uuid>` — храните его в локальном состоянии, чтобы при восстановлении использовать тот же ключ.
- Наружу отдаётся только `publicKey.encoded` (X.509 SubjectPublicKeyInfo).

### 2.2 Сервер: ключ подписи лицензий

- **Ed25519** (компактная подпись, быстрая проверка) — если платформа/библиотека поддерживает.
- Приватный ключ — только на сервере: переменная окружения/KMS/HSM, не в git.
- `kid` в заголовке токена позволяет ротировать ключи: старый ключ оставить для проверки старых токенов.

### 2.3 Совместимость с Android 11

- Ed25519 в JCA появился не во всех версиях Android. Для API 30 надёжнее:
  - **вариант A (рекомендую)**: подписывать лицензии **ECDSA P-256** — поддерживается платформой везде;
  - **вариант B**: Ed25519 через **BouncyCastle** (`org.bouncycastle:bcprov-jdk18on`) или Google Tink.
- Ниже примеры для обоих вариантов; выберите один и зафиксируйте в формате токена (`alg`).

---

## 3. Протокол API (пример)

Все запросы — HTTPS JSON. Заголовки:

| Заголовок | Значение |
|---|---|
| `X-LIC-Timestamp` | unix-время в мс (клиент синхронизирует по `serverTime`) |
| `X-LIC-Nonce` | UUID запроса (уникальный) |
| `X-LIC-Device` | deviceId (стабильный идентификатор установки) |
| `X-LIC-Signature` | Base64(ECDSA-SHA256(каноническая строка)) |

Каноническая строка:

```
LIC1\n<METHOD>\n<PATH>\n<timestamp>\n<nonce>\n<hex(sha256(body))>
```

`METHOD` — `GET`/`POST`, `PATH` — путь без query (`/v1/status`), `body` — точные байты тела (для GET — пусто).

Сервер:

1. проверяет `X-LIC-Timestamp` в окне ±120 секунд (защита от replay);
2. проверяет nonce в Redis (TTL 5 минут);
3. находит устройство по `X-LIC-Device`, берёт его публичный ключ;
4. проверяет подпись, затем обрабатывает запрос.

### Эндпоинты

| Метод | Путь | Назначение |
|---|---|---|
| POST | `/v1/register` | регистрация: publicKey, deviceId, vehicleId (VIN), appVersion |
| GET | `/v1/status` | текущее состояние лицензии (без токена) |
| POST | `/v1/trial` | запрос пробной лицензии (один раз на авто) |
| GET | `/v1/plans` | каталог тарифов |
| POST | `/v1/orders` | создать заказ (planCode, provider) |
| GET | `/v1/orders/{id}` | статус заказа (pending/paid/failed) |
| POST | `/v1/checkin` | периодическая проверка, продление `chk` |
| POST | `/v1/release` | отвязать устройство (перенос на новое ГУ) |

Ответы содержат `serverTime` (мс) — клиент по нему корректирует часы.

---

## 4. Токен лицензии

Компактный JWS-подобный формат:

```
base64url(header) . base64url(payload) . base64url(signature)
```

Header:

```json
{"alg":"EdDSA","typ":"GVL","kid":"k1"}
```

(для варианта A: `{"alg":"ES256","typ":"GVL","kid":"k1"}`)

Payload (пример):

```json
{
  "v": 1,
  "iat": 1765000000000,
  "exp": 1796536000000,
  "chk": 1765086400000,
  "grace": 604800000,
  "kind": "paid",
  "plan": "lifetime",
  "did": "a1b2...",
  "vid": "X9K...VIN",
  "lid": "lic_...",
  "bid": "bind_...",
  "seq": 7,
  "maxSeq": 7,
  "revoked": false
}
```

Правила проверки на клиенте:

1. разбить на 3 части, декодировать base64url;
2. проверить `header.typ == "GVL"`, `header.alg` ожидаемый, `kid` известен;
3. проверить подпись публичным ключом;
4. `v == 1`;
5. `did == локальный deviceId`, `vid == локальный vehicleId`;
6. `revoked == false`;
7. `now >= iat - skew` и `now <= exp + grace`;
8. `chk` — срок ближайшего check-in (просрочка → ограниченный режим, не мгновенная блокировка);
9. `seq` не меньше сохранённого (защита от отката на старый токен).

---

## 5. Клиент на Kotlin (Android 11+)

### 5.1 Ключ установки

```kotlin
object InstallKey {
    private const val KS = "AndroidKeyStore"
    private const val ALIAS = "lic_install"

    fun ensure(alias: String = ALIAS): String {
        val ks = KeyStore.getInstance(KS).apply { load(null) }
        if (!ks.containsAlias(alias)) {
            val kpg = KeyPairGenerator.getInstance("EC", KS)
            kpg.initialize(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build()
            )
            kpg.generateKeyPair()
        }
        return alias
    }

    fun publicKey(alias: String): ByteArray =
        KeyStore.getInstance(KS).apply { load(null) }
            .getCertificate(alias).publicKey.encoded   // отправляем на сервер при регистрации

    fun sign(alias: String, data: ByteArray): ByteArray {
        val ks = KeyStore.getInstance(KS).apply { load(null) }
        val key = ks.getKey(alias, null) as PrivateKey
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(key); update(data); sign()
        }
    }
}
```

### 5.2 Подпись запроса

```kotlin
fun canonical(method: String, path: String, ts: Long, nonce: String, body: ByteArray): ByteArray {
    val bodyHash = MessageDigest.getInstance("SHA-256").digest(body)
        .joinToString("") { "%02x".format(it) }
    return "LIC1\n$method\n$path\n$ts\n$nonce\n$bodyHash".toByteArray(Charsets.UTF_8)
}

fun signedHeaders(alias: String, method: String, path: String, body: ByteArray): Map<String, String> {
    val ts = System.currentTimeMillis()
    val nonce = UUID.randomUUID().toString().replace("-", "")
    val sig = InstallKey.sign(alias, canonical(method, path, ts, nonce, body))
    return mapOf(
        "X-LIC-Timestamp" to ts.toString(),
        "X-LIC-Nonce" to nonce,
        "X-LIC-Device" to DeviceId.get(context),
        "X-LIC-Signature" to Base64.encodeToString(sig, Base64.NO_WRAP),
        "Content-Type" to "application/json; charset=utf-8"
    )
}
```

### 5.3 Проверка токена (вариант A: ECDSA P-256)

```kotlin
object LicenseVerifier {
    // Публичный ключ сервера (X.509/SubjectPublicKeyInfo), вшит в APK
    private val SERVER_PUB = Base64.decode(
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...", Base64.NO_WRAP
    )

    fun verify(token: String, deviceId: String, vehicleId: String): JSONObject {
        val parts = token.split(".")
        require(parts.size == 3) { "bad token" }
        val header = JSONObject(String(b64(parts[0])))
        val payload = JSONObject(String(b64(parts[1])))
        val sig = b64(parts[2])

        require(header.getString("typ") == "GVL")
        require(header.getString("kid") == "k1")

        val pub = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(SERVER_PUB)) as ECPublicKey
        val ok = Signature.getInstance("SHA256withECDSA").run {
            initVerify(pub)
            update("${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII))
            verify(sig)
        }
        require(ok) { "Неверная подпись лицензии" }

        require(payload.getInt("v") == 1)
        require(payload.getString("did") == deviceId) { "Лицензия выдана другому устройству" }
        require(payload.getString("vid") == vehicleId) { "Лицензия выдана другому автомобилю" }
        require(!payload.optBoolean("revoked")) { "Лицензия отозвана" }

        val now = LicenseClock.now()
        require(now >= payload.getLong("iat") - 120_000) { "Лицензия ещё не действует" }
        require(now <= payload.getLong("exp") + payload.optLong("grace", 0)) { "Лицензия истекла" }
        require(payload.optLong("seq", 0) >= LicenseStore.seq()) { "Устаревший токен" }
        return payload
    }

    private fun b64(s: String): ByteArray =
        Base64.decode(s, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}
```

Вариант B (Ed25519, BouncyCastle):

```kotlin
val pub = Ed25519PublicKeyParameters(SERVER_PUB_ED25519, 0)
val verifier = Ed25519Signer().apply { init(false, pub) }
verifier.update("${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII))
require(verifier.verifySignature(sig))
```

---

## 6. Локальное хранение: AES-GCM в no_backup

- Файл: `context.noBackupFilesDir/license-v1.bin` (не попадает в бэкап).
- Ключ: AES-256-GCM в AndroidKeyStore (alias `lic_store`), IV — 12 байт в начале файла.
- Запись атомарная: `AtomicFile` (startWrite → write IV → write ciphertext → finishWrite).
- AAD (опционально): `deviceId` — защита от переноса файла между устройствами.

```kotlin
object LicenseStore {
    private const val KS = "AndroidKeyStore"
    private const val KEY_ALIAS = "lic_store"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(KS).apply { load(null) }
        if (!ks.containsAlias(KEY_ALIAS)) {
            val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KS)
            kg.init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            kg.generateKey()
        }
        return (ks.getKey(KEY_ALIAS, null) as SecretKey)
    }

    fun write(ctx: Context, json: JSONObject) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ct = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val file = AtomicFile(File(ctx.noBackupFilesDir, "license-v1.bin"))
        val out = file.startWrite()
        try {
            out.write(cipher.iv)
            out.write(ct)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out); throw e
        }
    }

    fun read(ctx: Context): JSONObject {
        val f = File(ctx.noBackupFilesDir, "license-v1.bin")
        if (!f.exists()) return JSONObject()
        val bytes = f.readBytes()
        val iv = bytes.copyOfRange(0, 12)
        val ct = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return JSONObject(String(cipher.doFinal(ct), Charsets.UTF_8))
    }
}
```

Состояние: `{"deviceId","vehicleId","token","tokenBinding","seq","serverTime","timeElapsed","offlineUptimeMs","signingKeyAlias"}`.

---

## 7. Защита от отката времени и оффлайна

```kotlin
class LicenseClock(private val state: JSONObject) {
    fun now(): Long {
        val server = state.optLong("serverTime", 0)
        if (server == 0L) return System.currentTimeMillis()
        val elapsed = state.optLong("timeElapsed", SystemClock.elapsedRealtime())
        val passed = SystemClock.elapsedRealtime() - elapsed
        val fromServer = server + passed
        // Берём минимум из серверного времени и системных часов — откат назад не помогает
        return minOf(fromServer, System.currentTimeMillis())
    }
}
```

Правила:

- при каждом ответе сервера сохранять `serverTime` + `elapsedRealtime` + счётчик загрузок;
- `now()` = минимум из «серверное + прошедшее» и системного времени;
- накапливать `offlineUptimeMs`; при превышении бюджета (например, 14 дней) — требовать онлайн;
- `chk`/`grace`: просрочка check-in → ограниченный режим (напоминание, потом блокировка функций);
- отзыв лицензии сервером — отдельное состояние `revoked`.

---

## 8. Сервер (пример на Python, FastAPI)

```python
# pip install fastapi uvicorn cryptography
import base64, json, os, time, uuid
from fastapi import FastAPI, Request, HTTPException
from cryptography.hazmat.primitives.asymmetric import ed25519
from cryptography.hazmat.primitives import serialization

app = FastAPI()

# приватный ключ подписи лицензий (в проде — KMS/HSM, не в git)
SIGN_KEY = ed25519.Ed25519PrivateKey.generate()
PUB = SIGN_KEY.public_key().public_bytes(
    serialization.Encoding.Raw, serialization.PublicFormat.Raw)

def b64u(b: bytes) -> str:
    return base64.urlsafe_b64encode(b).rstrip(b"=").decode()

def issue_token(device: dict, kind: str, plan: str, seq: int) -> str:
    now = int(time.time() * 1000)
    header = {"alg": "EdDSA", "typ": "GVL", "kid": "k1"}
    payload = {
        "v": 1, "iat": now, "exp": now + 365 * 86400_000,
        "chk": now + 30 * 86400_000, "grace": 7 * 86400_000,
        "kind": kind, "plan": plan,
        "did": device["device_id"], "vid": device["vehicle_id"],
        "lid": device["license_id"], "bid": device["binding_id"],
        "seq": seq, "maxSeq": seq, "revoked": False,
    }
    signing_input = f"{b64u(json.dumps(header, separators=(',',':')).encode())}." \
                    f"{b64u(json.dumps(payload, separators=(',',':')).encode())}"
    sig = SIGN_KEY.sign(signing_input.encode())
    return signing_input + "." + b64u(sig)

@app.post("/v1/register")
async def register(req: Request):
    body = await req.body()
    data = json.loads(body)
    # device_id, vehicle_id, public_key (base64 DER), app_version
    # сохранить публичный ключ; вернуть serverTime
    return {"serverTime": int(time.time() * 1000), "deviceId": data["device_id"]}
```

Проверка подписи запроса на сервере:

```python
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_der_public_key
import hashlib

def verify_request(device_pub_der: bytes, method: str, path: str,
                   ts: int, nonce: str, body: bytes, sig_b64: str) -> bool:
    if abs(int(time.time() * 1000) - ts) > 120_000:
        return False
    body_hash = hashlib.sha256(body).hexdigest()
    canon = f"LIC1\n{method}\n{path}\n{ts}\n{nonce}\n{body_hash}".encode()
    pub = load_der_public_key(device_pub_der)
    try:
        pub.verify(base64.b64decode(sig_b64), canon, ec.ECDSA(hashes.SHA256()))
        return True
    except Exception:
        return False
```

Прод-минимум: Redis для nonce/replay, rate limiting по deviceId/IP, вебхуки платёжного провайдера
с проверкой подписи, журнал событий лицензии (register/trial/purchase/checkin/revoke).

---

## 9. Оплата и триал

- **Тарифы**: `GET /v1/plans` (код, цена, валюта, период).
- **Заказ**: `POST /v1/orders` → сервер создаёт платёж у провайдера (YooKassa/CloudPayments/GetPlatinum)
  и возвращает `paymentUrl`; клиент открывает его во внешнем браузере (только https).
- **Вебхук** провайдера → сервер помечает заказ `paid` → выдаёт токен `kind=paid` (или фиксирует
  покупку до запроса статуса).
- **Статус**: `GET /v1/orders/{id}` — клиент опрашивает, пока `pending`.
- **Триал**: `POST /v1/trial`; сервер проверяет, что для VIN/deviceId trial ещё не выдавался
  (`trialAlreadyUsed`), опционально требует подтверждения (например, Telegram-бот), выдаёт токен `kind=trial`.
- **Восстановление/перенос**: `POST /v1/release` (отвязка) + повторная привязка с новым ключом;
  старый ключ помечается отозванным.

---

## 10. Безопасность и чек-лист

- В APK — только **публичные** ключи; никаких секретов, «мастер-паролей» и логики выпуска.
- Подпись запросов обязательна; сервер не доверяет `deviceId` без проверки подписи.
- Nonce + метка времени + окно — защита от replay.
- HTTPS; по желанию — certificate pinning (учтите ротацию сертификата).
- R8/ProGuard — от «скучающих», но не как защита.
- Проверка подписи APK на сервере (можно при регистрации) — от подмены клиента.
- Токен не логировать; файл состояния не в бэкап (`noBackupFilesDir`).
- Ротация ключа лицензий: `kid` + список доверенных публичных ключей в приложении (старый + новый).
- Отзыв: серверный флаг `revoked`, проверять при check-in.
- Для «привязки к авто» используйте VIN, для «привязки к установке» — deviceId/EC-ключ.
- Пробный период — по VIN + deviceId, чтобы не обходили переустановкой.
- Логи и метрики: регистрации, выдачи, оплаты, отказы, ошибки подписи.

## 11. Что протестировать

1. Первый запуск: ключ создан, регистрация прошла, состояние сохранено.
2. Повторный запуск: ключ читается из Keystore, токен валиден оффлайн.
3. Подмена файла лицензии → ошибка расшифровки/подписи, повторная регистрация.
4. Откат системных часов → `clock_rollback`, ограничение.
5. Долгий офлайн → `check_in_overdue`, требование сети.
6. Покупка: заказ → оплата → вебхук → токен; отмена/неуспех.
7. Триал: второй раз на тот же VIN → отказ.
8. Перенос на другое устройство: release → привязка нового ключа.
9. Отзыв лицензии на сервере → клиент видит `revoked`.
10. Ротация ключа подписи: старые токены ещё валидны, новые — с новым `kid`.
