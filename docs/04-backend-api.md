# 04 — Server va API

## 1. Muhit cheklovlari (cPanel shared hosting)
- Doimiy jarayon yo'q → barcha fon ishlari cron orqali, har biri **≤ 50 s** ishlashi va lock fayl (`storage/locks/*.lock`, `flock`) bilan bir vaqtda ikki marta ishga tushmasligi kerak.
- Katta ishlar bo'laklarga bo'linadi (`cursor` jadvali `job_state`).
- Javoblar gzip bilan (`Content-Encoding: gzip`). Snapshot tayyor fayl sifatida beriladi (`readfile`), har so'rovda qayta yig'ilmaydi.

## 2. Autentifikatsiya

### 2.1 Ro'yxatdan o'tish
`POST /v1/devices/register`
```json
{ "install_id": "uuid-v4", "platform": "android", "os": 29, "model": "MTK8227L",
  "app_version": "1.0.0", "head_unit": true }
```
Javob:
```json
{ "device_id": "d_8f3k...", "device_secret": "base64-32-bayt", "trust": 0.5 }
```
`device_secret` qurilmada Android Keystore kaliti (AES-256-GCM) bilan shifrlangan holda saqlanadi (API 23+). `EncryptedSharedPreferences` (`security-crypto`) ishlatilmaydi: kutubxona eskirgan (deprecated) deb e'lon qilingan.

`install_id` qayta yuborilsa (ilova ma'lumotlari tiklangan), server o'sha `device_id` uchun **yangi** `device_secret` beradi, eskisi bekor bo'ladi.

### 2.2 So'rov imzosi
Har so'rov sarlavhalari:
```
X-Device-Id: d_8f3k...
X-Timestamp: 1733400000            (unix soniya, server bilan farq ≤ 300 s)
X-Signature: hex(HMAC_SHA256(secret, method + "\n" + path + "\n" + timestamp + "\n" + sha256(body)))
```
- `path` — so'rov qatori: yo'l va so'roq belgisidan keyingi qism, yuborilgandek (`/v1/cameras/delta?since=18200`). Shunda `since` kabi parametrlarni ham o'zgartirib bo'lmaydi.
- `sha256(body)` — hex, kichik harflar; tanasiz so'rovda bo'sh qatorning xeshi (`e3b0c442...b855`).

Noto'g'ri imzo, noma'lum yoki bloklangan qurilma → `401` (`code`: `unauthorized`). Vaqt farqi 300 s dan katta → `401` (`code`: `clock_skew`). Server vaqti har javobning `Date` sarlavhasida qaytadi, mijoz farqni saqlab tuzatadi va so'rovni bir marta qaytaradi.

Imzosiz endpointlar: `GET /v1/health`, `POST /v1/devices/register`. Qolganlari imzo talab qiladi.

### 2.3 Cheklovlar (rate limit)
| Endpoint | Limit |
|---|---|
| `reports` | 20 / 24 soat, 1 / 20 s |
| `votes` | 60 / 24 soat |
| `telemetry/*` | 10 / soat |
| `live` | 1 / 30 s |
| boshqalar | 120 / soat |
MySQL `rate_limits` jadvalida (`device_id`, `bucket`, `window_start`, `count`). Oshsa → `429` + `Retry-After`.

## 3. Endpointlar

Barchasi `/v1` ostida, JSON, UTF-8. Xato formati:
```json
{ "error": { "code": "rate_limited", "message": "..." } }
```

### 3.1 Konfiguratsiya
`GET /v1/config` → masofaviy sozlamalar (dvigatel parametrlarini ilovani yangilamasdan o'zgartirish uchun):
```json
{ "min_app_version": 100, "lookahead_s": 25, "lookahead_min_m": 300, "lookahead_max_m": 1200,
  "cross_max_m": 35, "verify_prompts_per_trip": 3, "live_poll_s": 60, "telemetry_enabled": true }
```

### 3.2 Snapshot
`GET /v1/cameras/snapshot` (`If-None-Match` qo'llab-quvvatlanadi)
```json
{ "version": 18342, "generated_at": "2026-12-05T12:00:00Z",
  "cameras": [
    [10233, "SPEED_FIXED", 38.27431, 67.89712, 215, 70, 0.92, "A", 0],
    ...
  ],
  "avg_sections": [ [501, 10240, 10241, 4820, 70] ]
}
```
Kamera massivi tartibi: `[id, type, lat, lng, heading|null, limit|null, conf, status(A=ACTIVE,S=STALE), flags]`.
`flags` bitlari: `1=hotspot`, `2=osm`, `4=locked`.
Ixcham massiv — 10 000 kamera ≈ 450 KB JSON → gzip ≈ 120 KB.

`?country=UZ` — mamlakat paketi (§3.2a); berilmasa birinchi mamlakat (`UZ`). Ro'yxatda yo'q kod → 400.

### 3.2a Mamlakat paketlari
`GET /v1/regions`
```json
{ "version": 18342,
  "regions": [ { "code": "UZ", "cameras": 4120, "bytes": 51234, "bbox": [37.17, 55.99, 45.59, 73.15] },
               { "code": "RU", "cameras": 31870, "bytes": 402311, "bbox": [41.18, 19.6, 81.9, 180.0] } ] }
```
- Mamlakatlar `COUNTRIES` sozlamasidan (standart `UZ,RU,KZ,KG,TJ`). `bytes` — gzip snapshot hajmi, `bbox` — `[janub, g'arb, shimol, sharq]`, ilova "Siz shu yerdasiz" belgisini qo'yishi uchun.
- Ilova faqat foydalanuvchi tanlagan paketlarni saqlaydi va har biri uchun alohida snapshot/delta oladi; birinchi ishga tushganda `UZ` o'rnatiladi. Paketlar telefonda Room'da turadi va internetsiz ishlaydi.
- Javob `snapshot-build` yozgan `storage/snapshots/regions.json` dan beriladi.

### 3.3 Delta
`GET /v1/cameras/delta?since=18200&country=UZ` (`country` — §3.2 dagidek)
```json
{ "version": 18342, "upserts": [ [...] ], "deletes": [10011, 10099], "full_required": false,
  "avg_sections": [ [501, 10240, 10241, 4820, 70] ] }
```
`since` 2000 versiyadan eski bo'lsa → `full_required: true`, mijoz snapshot oladi.
`avg_sections` — har doim to'liq ro'yxat (yuzlab qator, kichik): uchastkalar uchun alohida delta yuritilmaydi.
Delta `cameras.version` bo'yicha bazadan to'g'ridan-to'g'ri olinadi (`idx_status_version`); alohida delta fayllari yozilmaydi.

### 3.4 Jonli qatlam
`GET /v1/live?lat=38.27&lng=67.89&r=30` (km, maks. 50)
```json
{ "events": [ [90012, "MOBILE_RADAR", 38.281, 67.902, 30, 2, 1733402100] ],
  "candidates": [ [10511, "SPEED_FIXED", 38.274, 67.897, 210] ],
  "verify_ids": [10233] }
```
Tartib: `[id, type, lat, lng, heading|null, confirmations, expires_at]`.
`candidates` — radiusdagi `CANDIDATE` obyektlar `[id, type, lat, lng, heading|null]`: ular snapshot'da yo'q, lekin mijoz ulardan o'tganda tasdiqlash so'raydi (02 §7). `verify_ids` — tasodifiy tanlangan ACTIVE obyektlar (har biri qurilma va kun bo'yicha ~1/20 ehtimol).

### 3.5 Xabar berish
`POST /v1/reports`
```json
{ "client_id": "uuid", "type": "MOBILE_RADAR", "lat": 38.2812, "lng": 67.9021,
  "heading": 32, "speed_kmh": 64, "accuracy": 6, "ts": 1733401900, "source": "button" }
```
`source`: `button | laser`. Javob: `{ "status": "merged", "object_id": 90012 }` yoki `"created"`. `client_id` bo'yicha idempotent.

### 3.6 Ovoz berish
`POST /v1/votes`
```json
{ "client_id": "uuid", "kind": "camera", "object_id": 10233, "value": 1, "ts": 1733401950,
  "lat": 38.2745, "lng": 67.8973 }
```
`kind`: `camera` (standart) yoki `live` — jonli voqea va kamera id'lari alohida. `value`: `1` = bor, `-1` = yo'q. Javob: `{ "status": "applied" }`, `"duplicate"` (shu kuni shu obyektga ovoz bergan) yoki `"ignored"` (uzoqda yoki obyekt yo'q). Qurilma o'sha paytda obyektdan ≤ 300 m da bo'lishi tekshiriladi.

### 3.7 Telemetriya
`POST /v1/telemetry/brake` — to'plam, maks. 200 ta:
```json
{ "client_id": "uuid", "events": [ { "lat": 38.27, "lng": 67.89, "heading": 210, "v0": 78, "vmin": 62, "v1": 75,
                "acc": 5, "hour": 1733400000 } ] }
```
`POST /v1/telemetry/passes` — kunlik hisob:
```json
{ "client_id": "uuid", "day": "2026-12-05", "cells": { "tq2x8kd:4": 3, "tq2x8kf:4": 1 } }
```
Kalit: `geohash7:heading_bucket(0–7)`.
`client_id` bo'yicha idempotent (javob yo'qolib, navbat qayta yuborsa, ikki marta sanalmaydi). Javob: `{ "accepted": 12 }` — chegaradan tashqaridagi alohida yozuvlar tashlab yuboriladi, butun to'plam emas.

`POST /v1/telemetry/laser-raw` — laser modulning o'rganish rejimi yozuvlari (08 §3.5), maks. 200 paket, faqat `devices.lab = 1` qurilmalardan (aks holda `403 not_lab_device`):
```json
{ "client_id": "uuid", "packets": [ { "t": 1764936000, "sensor": 0, "ipi_us": [1002, 998, 1001] } ] }
```
Har paketda 4…120 ta IPI (1…65535 µs). `client_id` bo'yicha idempotent. Javob: `{ "accepted": 37 }`. Rate limit `telemetry/*` bilan umumiy. Admin panelda qurilma qatorida "Sinov qurilmasi" tugmasi `lab` ni yoqadi/o'chiradi (audit bilan).

### 3.8 Ilova yangilanishi (Play'siz magnitolalar uchun)
`GET /v1/app/latest` → `{ "version_code": 104, "version_name": "1.0.4", "url": "https://.../ogoh-1.0.4.apk", "sha256": "...", "notes_uz": "..." }`
APK ni `android` CI ishi FTP orqali `public/downloads/` ga, ma'lumotni `storage/app/latest.json` ga yuklaydi (SETUP §4.1). Fayl bo'lmasa javob `204`. Mijoz SHA-256 ni tekshiradi. Imzosiz, rate limit `config` bilan umumiy.

### 3.9 Crash hisobotlari
`POST /v1/crash` — ACRA formatida (JSON, ≤ 256 KB), imzosiz (crash qurilma ro'yxatdan o'tmasdan ham bo'lishi mumkin), IP bo'yicha soatiga 30 ta. `storage/crash/YYYY-MM-DD/<uuid>.json` ga yoziladi (30 kundan eskisi `cleanup` da o'chadi), admin panelda "Xatolar" sahifasida ro'yxat. Javob `204`.

### 3.10 Maxfiylik siyosati
`GET /privacy` — uz/ru HTML sahifa (Play Store va onboarding havolasi).

## 4. Cron vazifalar

| Vazifa | Jadval | Ish |
|---|---|---|
| `osm-import` | `*/10 2-4 * * *` | Har ishda bitta hudud: Overpass → nomzodlar/yangilash (02, §3) |
| `cluster` | `*/10 * * * *` | Passiv klasterlash (02, §5.3); natija `storage/passive/candidates.geojson` (admin panel kelguncha) |
| `osm-signals` | `45 3 * * 0` | OSM svetoforlari (`traffic_signals` jadvali) — klaster svetofor filtri uchun (02, §5.3 p.4) |
| `score` | `*/5 * * * *` | Kutilayotgan signallarni `conf` ga qo'llash, holat o'tishlari, `version` oshirish |
| `live-expire` | `* * * * *` | Muddati o'tgan jonli voqealarni o'chirish |
| `decay` | `0 * * * *` | Eskirish (02, §6.3) |
| `snapshot-build` | `*/10 * * * *` | O'zgarish bo'lsa har mamlakat uchun snapshot (`storage/snapshots/<cc>/`) + `regions.json` |
| `cleanup` | `30 4 * * *` | 30 kundan eski `brake_events`, 90 kundan eski `rate_limits`, crash fayllar |

cPanel'da bitta yozuv: `* * * * * php /home/USER/ogoh/backend/bin/cron.php` — u ichida jadvalni o'zi tekshiradi.

## 5. Admin panel (`/admin`)
- Kirish: login + parol (bcrypt) + TOTP (2FA, RFC 6238, 30 s, ±1 qadam). Admin faqat cPanel Terminal'dan yaratiladi: `php bin/admin.php create <login>` (parol so'raladi, TOTP kaliti va `otpauth://` havolasi chiqadi). IP bo'yicha 15 daqiqada 10 ta urinish.
- Sessiya: tasodifiy token cookie'da (`HttpOnly`, `Secure`, `SameSite=Strict`), bazada faqat SHA-256 xeshi (`admin_sessions`), 12 soat. Har POST forma CSRF tokeni bilan.
- Har o'zgartiruvchi amal `audit_log` ga (kim, nima, oldingi/yangi qiymat) va kamera bo'lsa `confidence_log` ga (`reason='admin'`) yoziladi va `version` oshadi.
- **Xarita:** Leaflet, OSM tayllar. Qatlamlar: ACTIVE, STALE, CANDIDATE (passiv/xabar), jonli. Nuqtani bosish → tafsilotlar: manbalar, signallar tarixi, ovozlar, `conf` grafik.
- **Amallar:** tasdiqlash, rad etish, tur/chegara/yo'nalishni o'zgartirish (xaritada yo'nalish strelkasini aylantirib), birlashtirish (2 nuqta → 1), `lock`.
- **Navbat:** "Ko'rib chiqish kerak" — ziddiyatli obyektlar (30 kunda ≥ 3 "Ha" va ≥ 3 "Yo'q"), passiv nomzodlar (bayroq 8), 14 kundan beri nomzod bo'lib turganlar.
- **Qurilmalar:** trust, xabarlar soni, bloklash.
- **Statistika:** 02-hujjat §9 ko'rsatkichlari (viloyat o'rniga hozircha mamlakat bo'yicha), cron ishlarining oxirgi ishga tushishi (`job_state`).
- **Audit:** oxirgi amallar ro'yxati.
- iPad'da qulay: minimal kenglik 768 px, tugmalar ≥ 44 px.
- Dizayn: ilova bilan bir xil tokenlar (06-hujjat), yorug' mavzu.

## 6. Deploy
```
ssh → cd ~/ogoh && git pull && cd backend && composer install --no-dev -o && php bin/migrate.php
```
- `public/` — subdomen document root. `src/`, `storage/`, `.env` — document root'dan tashqarida.
- Migratsiyalar: `migrations/NNNN_name.sql`, `schema_migrations` jadvali.
