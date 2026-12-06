# 01 — Umumiy arxitektura

## 1. Tizim tarkibi

```
┌──────────────────────────── Avtomobil ────────────────────────────┐
│                                                                   │
│  ┌─────────────── Android ilova (OGOH) ───────────────┐           │
│  │  LocationEngine ─► AlertEngine ─► UI / Overlay      │  BLE     │
│  │        │               ▲    └──► VoiceOutput        │◄──────┐  │
│  │        ▼               │                            │       │  │
│  │  BrakeDetector    CameraIndex (RAM)                 │  ┌────┴─────────┐
│  │        │               ▲                            │  │ OGOH Laser   │
│  │        ▼               │                            │  │ ESP32-C3 +   │
│  │  TelemetryQueue   Room DB (offline baza)           │  │ IR fotodiod  │
│  └────────┬──────────────┬─────────────────────────────┘  └──────────────┘
└───────────┼──────────────┼────────────────────────────────────────┘
            │ HTTPS        │ HTTPS (snapshot / delta / live)
            ▼              │
┌──────────────────── Server (cPanel, PHP 8.2 + MySQL) ─────────────┐
│  REST API (Slim 4)   ◄──── Admin panel (veb, iPad uchun moslashgan)│
│        │                                                          │
│  MySQL: cameras, candidates, reports, votes, brake_events, ...    │
│        ▲                                                          │
│  Cron: osm-import · cluster · score · decay · snapshot-build      │
│        ▲                                                          │
│  Overpass API (OpenStreetMap)                                     │
└───────────────────────────────────────────────────────────────────┘
```

## 2. Android ilova

### 2.1 Platforma
| Parametr | Qiymat | Sabab |
|---|---|---|
| `minSdk` | 23 (Android 6.0) | Eski magnitolalar |
| `targetSdk` / `compileSdk` | 35 | Play talabi |
| Til | Kotlin 2.x | |
| UI | Jetpack Compose (Material3 faqat asos sifatida, ko'rinishi to'liq o'zimizniki) | |
| Yo'nalishlar | Landscape (magnitola), portrait va landscape (telefon) | |
| ABI | `armeabi-v7a`, `arm64-v8a` | Magnitolalarning ko'pi 32-bit |

### 2.2 Gradle modullari

```
:app                      — Application, DI, navigation, MainActivity
:core:model               — sof Kotlin: Camera, CameraType, GeoPoint, Alert, ... (Android'siz)
:core:designsystem        — tokenlar, shriftlar, ikonkalar, komponentlar
:core:database            — Room: CameraEntity, LiveEventEntity, QueueEntity, DAO
:core:network             — OkHttp, Retrofit, kotlinx.serialization, DTO, auth interceptor
:core:datastore           — Proto/Preferences DataStore: sozlamalar
:core:location            — LocationManager wrapper, GPS filtri, dead reckoning
:core:audio               — VoiceOutput: SoundPool, audio focus, ibora yig'uvchi
:engine:alert             — sof Kotlin: CameraIndex, AlertEngine, AverageSpeedTracker
:engine:brake             — sof Kotlin: BrakeDetector (passiv aniqlash)
:data:cameras             — CameraRepository: sync (snapshot/delta), indeksni yangilash
:data:reports             — ReportRepository, VoteRepository, TelemetryRepository (navbat + WorkManager)
:hw:laser                 — BLE: skanerlash, ulanish, protokol dekoderi
:service:drive            — DriveService (foreground), BootReceiver, OverlayController
:feature:drive            — Asosiy ekran
:feature:map              — Xarita ekrani (MapLibre)
:feature:report           — Xabar berish sheet
:feature:settings         — Sozlamalar
:feature:module           — Laser modulni ulash va holati
:feature:onboarding       — Ruxsatlar oqimi
:tools:detekt-rules       — sof Kotlin: loyiha detekt qoidalari (dizayn tokenlari), faqat CI tekshiruvi uchun
```

### 2.3 Bog'liqlik qoidalari
- `:feature:*` → `:core:*`, `:data:*`. Feature'lar bir-biriga bog'lanmaydi.
- `:service:drive` → `:engine:*`, `:data:*`, `:core:location`, `:core:audio`, `:hw:laser`.
- `:engine:*` → faqat `:core:model`. Android API ishlatilmaydi → JVM unit testlar tez ishlaydi.
- `:data:cameras` → `:engine:alert`: sync'dan keyin `CameraIndex` ni u quradi va almashtiradi (§2.5 p.6).
- `:app` hamma narsani yig'adi.

### 2.4 Ruxsat etilgan kutubxonalar
| Maqsad | Kutubxona |
|---|---|
| DI | Hilt |
| UI | Compose BOM, Navigation Compose |
| DB | Room (KSP) |
| Sozlamalar | DataStore |
| Tarmoq | OkHttp 4, Retrofit 2, kotlinx.serialization (ixcham massivli javoblar uchun Retrofit shart emas — `OkHttp` + `JsonArray`) |
| Fon ishlari | WorkManager |
| Xarita | MapLibre Native Android |
| BLE | Nordic Android-BLE-Library (ruxsat etilgan; 9-bosqichda kerak bo'lmadi: `:hw:laser` Android'ning o'z `BluetoothGatt` API si ustida ketma-ket operatsiyalar navbati bilan yozildi — protokol kichik, qo'shimcha kutubxona yo'q) |
| Firmware BLE (ESP32-C3) | NimBLE-Arduino 1.4.x (h2zero, Apache-2.0) — Bluedroid'dan kichik, ikki OTA bo'limiga sig'adi (08 §4). Testlar: PlatformIO `native` + Unity |
| Asinxronlik | Kotlin Coroutines (`Flow`, `StateFlow`) |
| Log | Timber |
| Crash | ACRA (o'z serverimizga yuboradi; Firebase yo'q, magnitolalarda GMS bo'lmasligi mumkin) |
| Test | JUnit5, Turbine, MockK, Robolectric (faqat kerak joyda; JUnit4 runner bilan ishlagani uchun `junit-vintage-engine` orqali) |
| Skrinshot testlari | Roborazzi (Robolectric ustida, emulator kerak emas — 10-hujjat, 1-bosqich) |
| Statik tahlil | ktlint, detekt + `detekt-api` (o'z qoidalarimiz uchun `:tools:detekt-rules`) |

### 2.4.1 Xarita tayl manbasi (0-bosqichda tanlandi)
**Tanlov: OpenFreeMap** (`https://tiles.openfreemap.org`, OpenMapTiles sxemasidagi vektor tayllar).

| Mezon | OpenFreeMap | MapTiler (bepul tarif) |
|---|---|---|
| API kalit | Kerak emas | Kerak — ochiq repo va APK ichidan kalit oson olinadi |
| Limit | So'rov limiti yo'q (ochiq, xayriya hisobidan) | 100 000 so'rov/oy, oshsa xizmat to'xtaydi |
| Tijorat foydalanish | Ruxsat | Bepul tarifda cheklangan, pullik tarif kerak |
| Ma'lumot | OSM (ODbL), O'zbekiston to'liq | OSM + o'z qatlamlari |
| MapLibre bilan | To'liq mos | To'liq mos |

Sabablar: kalit sir sifatida saqlab bo'lmaydi (APK ochiq), foydalanuvchilar soni oshganda limitga urilmaslik, nol xarajat.
Xavf: OpenFreeMap kafolatsiz (SLA yo'q). Shuning uchun:
- Uslub JSON ichidagi tayl URL ilovaga qattiq yozilmaydi — `GET /v1/config` da `map_tiles_url` maydoni bilan almashtiriladi (3-bosqichda qo'shiladi). Kerak bo'lsa MapTiler'ga yoki o'z tayl serverimizga kod o'zgarmasdan o'tiladi.
- Xarita ilovaning ikkinchi darajali ekrani: tayllar ochilmasa ham ogohlantirish ishlayveradi (baza Room'da).
- Atributsiya: "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors".

### 2.5 Ishlash oqimi (runtime)
1. `DriveService` (foreground, `foregroundServiceType="location|connectedDevice"`; 2-bosqichda faqat `location` — Android 14+ da `connectedDevice` turi Bluetooth ruxsatlarisiz ishga tushmaydi, shuning uchun u BLE bilan birga 9-bosqichda qo'shiladi) ilova ochilganda yoki magnitola yonganda (`BOOT_COMPLETED`, `ACTION_MY_PACKAGE_REPLACED`) ishga tushadi.
2. `LocationEngine` 1 Hz GPS fiksatsiyalarini filtrlaydi → `Flow<Fix>`.
3. `AlertEngine` har fiksatsiyada `CameraIndex` dan nomzodlarni oladi → `StateFlow<DriveState>`.
4. `DriveState` UI, Overlay va VoiceOutput tomonidan kuzatiladi. **Yagona haqiqat manbai** — `DriveState`.
5. `BrakeDetector` parallel ravishda tormozlash voqealarini topadi → `outbox` (Room, `kind = brake | passes`) → WorkManager yuboradi: safar oxirida va har qanday xabar/ovoz bilan birga, voqealar bitta to'plamga (≤ 200) birlashtiriladi. Soatiga 10 so'rov chegarasi (04 §2.4) shu tufayli oshmaydi.
6. `CameraRepository` ilova ochilganda va har 6 soatda delta sync qiladi; harakat paytida har 60 soniyada atrofdagi jonli voqealarni (`live`) yangilaydi.
7. `LaserClient` modul ulangan bo'lsa, BLE voqealarini `AlertEngine` ga `ExternalSignal` sifatida beradi.

### 2.6 Magnitola xususiyatlari
- **Avto-start:** `BOOT_COMPLETED` + ba'zi magnitolalarda ACC ON signali (`android.intent.action.ACC_ON` kabi vendor intentlar — ro'yxat `docs/11-quality.md` da). Sozlamada o'chirib qo'yiladi.
- **Fon cheklovlari:** batareya optimallashtirishdan chiqarish so'raladi; vendor "app killer" bo'lsa, onboarding'da qo'llanma ko'rsatiladi.
- **Overlay:** `SYSTEM_ALERT_WINDOW`. Navigator (Yandex, Google Maps) ustida kichik panel.
- **Play Store yo'q bo'lishi mumkin:** ilova o'zini yangilay oladi (`/v1/app/latest` → APK yuklash → `PackageInstaller`).
- **Audio:** navigator ovozi bilan to'qnashmaslik uchun `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`.

## 3. Server

| Parametr | Qiymat |
|---|---|
| Til | PHP 8.2+, `declare(strict_types=1)` |
| Freymvork | Slim 4 + PHP-DI |
| DB | MySQL 8 / MariaDB 10.6+ (hostingdagi) |
| Fon ishlari | cPanel cron (eng kichik interval 1 daqiqa) |
| Domen | `ogoh.itcode.uz` (subdomen, 11-bosqichda tanlandi) |
| Deploy | GitHub Actions → FTPS (`lftp mirror`): `composer install --no-dev` CI'da, serverda composer/Terminal kerak emas; migratsiyalarni keyingi cron daqiqasi bajaradi (`storage/deploy/migrate.flag`) |
| Admin | `/admin` — server-rendered (oddiy PHP shablonlar `templates/admin/`, har chiqish `e()` bilan ekranlanadi; Twig olinmadi — bitta kutubxona kam, shablonlar oddiy) + Leaflet 1.9.4 (BSD-2, `public/assets/admin/` ga joylangan, CDN'siz) |
| Kesh | Fayl kesh: tayyor snapshot `.json.gz` fayllar `storage/snapshots/` da |

Batafsil: [04-backend-api.md](04-backend-api.md), [05-database.md](05-database.md).

## 4. Laser moduli
ESP32-C3, BLE 5. Passiv qabul qilgich: hech narsa nurlantirmaydi. Batafsil: [08-laser-module.md](08-laser-module.md).

## 5. Xavfsizlik va maxfiylik
- Qurilma ro'yxatdan o'tganda tasodifiy `device_id` (UUIDv4) va server bergan `device_secret` oladi. Har so'rov HMAC-SHA256 bilan imzolanadi (04-hujjat, §2).
- **To'liq marshrut hech qachon yuborilmaydi.** Faqat tormozlash voqealari (nuqta + tezliklar) va kesilgan "o'tish hisoblari" (02-hujjat, §4.3).
- Telemetriya ixtiyoriy (onboarding'da aniq so'raladi, sozlamada o'chiriladi).
- OpenStreetMap ma'lumotlari ODbL litsenziyasida: ilovada "© OpenStreetMap contributors" ko'rsatiladi; OSM'dan kelgan yozuvlar `source='osm'` bilan belgilanadi. Bazani tarqatishdan oldin ODbL talablarini yurist bilan aniqlang.
