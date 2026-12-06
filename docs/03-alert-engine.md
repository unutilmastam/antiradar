# 03 — Ogohlantirish dvigateli

Modullar: `:core:location` (GPS), `:engine:alert` (sof Kotlin). Maqsad: kerakli kamerada **har doim** ogohlantirish, kerakmasida **hech qachon**.

## 1. GPS kirishi (`LocationEngine`)

### 1.1 Manba
- `LocationManager.requestLocationUpdates(GPS_PROVIDER, 1000 ms, 0 m)`.
- `NETWORK_PROVIDER` faqat boshlang'ich taxminiy joy uchun (ogohlantirishda ishlatilmaydi).
- GNSS holati (`GnssStatus`) kuzatiladi: ishlatilgan sun'iy yo'ldoshlar soni UI status qatorida.

### 1.2 Filtrlash
Har bir `Location` → `Fix` ga aylanadi yoki tashlanadi:
| Qoida | Qiymat |
|---|---|
| `accuracy` | > 30 m → tashlanadi (ogohlantirish "GPS zaif" holatiga o'tadi, 5 s dan keyin) |
| Sakrash | oldingi fiksatsiyadan masofa / vaqt > 70 m/s (252 km/soat) → tashlanadi |
| Eski fiksatsiya | `elapsedRealtimeNanos` bo'yicha > 3 s eski → tashlanadi |
| Tezlik | `location.speed` (Doppler) ishlatiladi; yo'q bo'lsa — ikki fiksatsiyadan hisoblanadi |
| Silliqlash | Tezlik: 1D Kalman (`q = 0.5`, `r = accuracy_speed² yoki 1.0`). Koordinata: silliqlanmaydi (kechikish bermaslik uchun) |
| Yo'nalish (heading) | `v ≥ 8 km/soat` bo'lsa `location.bearing` (yoki 2 nuqtadan); pastroq tezlikda oxirgi ishonchli yo'nalish saqlanadi |

### 1.3 Dead reckoning
GPS yo'qolsa (tunnel, ko'prik ostida): oxirgi tezlik va yo'nalish bilan **10 s** gacha pozitsiya ekstrapolyatsiya qilinadi (`Fix.isPredicted = true`). 10 s dan keyin — "GPS yo'q" holati, faol ogohlantirishlar muzlatiladi (o'chirilmaydi) 30 s gacha.

### 1.3.1 GPS holatlari (`GpsStatus`)
| Holat | Qachon | UI (StatusStrip nuqtasi) |
|---|---|---|
| `SEARCHING` | Ishga tushgandan beri bitta ham qabul qilingan fiksatsiya yo'q | `state.caution` |
| `OK` | Oxirgi qabul qilingan fiksatsiya ≤ 2 s oldin | `state.ok` |
| `PREDICTED` | 2–10 s fiksatsiya yo'q, dead reckoning ishlayapti | `state.caution` |
| `WEAK` | > 5 s qabul qilingan fiksatsiya yo'q, lekin `accuracy > 30 m` sababli tashlanayotganlari kelyapti | `state.caution` |
| `LOST` | > 10 s qabul qilingan fiksatsiya yo'q | `state.caution` |

`WEAK` va `PREDICTED` bir vaqtda bo'lishi mumkin: 5–10 s oralig'ida pozitsiya hali ekstrapolyatsiya qilinadi, holat esa `WEAK`.

### 1.4 Tezlik — speedometr emas, GPS
Mashina speedometri odatda 3–8% ko'proq ko'rsatadi. OGOH GPS tezligini ko'rsatadi. Sozlamada "Speedometrga moslash" (`+0…+10%`, standart `0`) — faqat ekrandagi raqam uchun, mantiq doim GPS bilan.

## 2. Kamera indeksi (`CameraIndex`)

- Butun baza RAM'da (10 000 obyekt ≈ 1 MB). Room'dan ilova ishga tushganda yuklanadi, sync'dan keyin atomik almashtiriladi (`AtomicReference<IndexSnapshot>`).
- To'r: `0.01° × 0.01°` katakchalar (`HashMap<Long, IntArray>`). Kalit serverdagi `cell` ustuni bilan bir xil: `floor(lat*100) * 100000 + floor(lng*100)` (`GeoCell`, 05 §1) — Room va server indekslari bitta formulada.
- So'rov: joriy katakcha + 8 qo'shni (≈ 3.3 × 2.7 km maydon) → ≈ 0.1 ms.
- Masofa: ekvirektangulyar yaqinlashish (`< 5 km` da xato < 0.1%). Haversine faqat testlarda tekshiruv uchun.

## 3. Nomzodni tanlash (har fiksatsiyada)

Belgilar:
- `P` — mashina joyi, `H` — mashina yo'nalishi, `v` — tezlik (m/s).
- Kamera `C`: joyi, `C.heading` (yoki null), `C.type`.
- `d` — `P` dan `C` gacha masofa.
- `β` — `P` dan `C` ga azimut. `Δ = angleDiff(β, H)` (−180…180).
- `along = d·cos Δ` (oldinga masofa), `cross = |d·sin Δ|` (yon masofa).

### 3.1 Ko'rish masofasi
```
L = clamp(v · 25 s, 300 m, 1200 m)
```
| Tezlik | L |
|---|---|
| 40 km/soat | 300 m |
| 60 km/soat | 417 m |
| 90 km/soat | 625 m |
| 120 km/soat | 833 m |

`AVG_START`, `POLICE_POST`: `L + 300 m`. `MOBILE_RADAR`: `L + 200 m`.

`L` — ogohlantirish **boshlanadigan** masofa. Masalan, 120 km/soatda kamera 833 m dan, kamida 800 m dan e'lon qilinadi (11-hujjat S10).

### 3.2 Mos kelish shartlari (hammasi bajarilishi kerak)
| # | Shart | Qiymat |
|---|---|---|
| 1 | Oldinda | `along > −15 m` va `along ≤ L + v · 1 s` (bir fiksatsiya zaxirasi: §3.3 dagi 2-fiksatsiya histerezisi tufayli ogohlantirish aynan `L` masofada boshlanadi, undan keyin emas) |
| 2 | Yon masofa | `cross ≤ 35 m` (shahar), `cross ≤ 45 m` agar `v > 80 km/soat` |
| 3 | Kamera yo'nalishi | `C.heading == null` yoki `|angleDiff(C.heading, H)| ≤ 40°` |
| 4 | Burchak | `d > 120 m` bo'lsa `|Δ| ≤ 20°`; `d ≤ 120 m` da 2-shart yetarli |
| 5 | Harakat | `v ≥ 5 km/soat` (to'xtab turganda yangi ogohlantirish boshlanmaydi) |

### 3.3 Histerezis
- **Boshlash:** shartlar **ketma-ket 2 fiksatsiyada** bajarilishi kerak.
- **Saqlash:** boshlangan ogohlantirish 1–4 shartlarning kengaytirilgan varianti bilan tekshiriladi: `cross ≤ 55 m`, `|angleDiff| ≤ 60°`. Bajarilmasa ketma-ket **3 fiksatsiya** dan keyin bekor.
- **Tugash:** `along < −30 m` va saqlash shartlari bajariladi (o'tib ketdi) → `PASSED`. Saqlash shartlari bajarilmasa (kamera burilishdan keyin yon tomonda qoldi), bu `PASSED` emas: odatdagidek 3 fiksatsiyadan keyin ovozsiz bekor (S4).
- Bekor qilingan (yo'ldan burilgan) ogohlantirish uchun ovozli xabar yo'q, faqat kartochka yo'qoladi.
- Bitta kamera bir safarda 10 daqiqa ichida qayta ogohlantirilmaydi (aylanma yo'l, U-burilishdan tashqari: yo'nalish 150°+ o'zgarsa reset).

### 3.4 Bir nechta kamera
- Faol ogohlantirishlar `along` bo'yicha tartiblanadi. Asosiy kartochka — eng yaqini. Keyingi 2 tasi kichik ro'yxatda.
- Ikki kamera < 80 m oraliqda → bitta guruh, bitta ovozli xabar ("Ikki kamera").

## 4. Ogohlantirish bosqichlari

```
IDLE ─► APPROACH ─► NEAR ─► (OVER) ─► PASSED ─► IDLE
```
| Bosqich | Kirish sharti | Ekran | Ovoz |
|---|---|---|---|
| `APPROACH` | §3 bo'yicha boshlandi | Kartochka, chegara `caution` | Tur + chegara iborasi (09-hujjat) |
| `NEAR` | `along ≤ max(150 m, v · 8 s)` | Masofa raqami kattalashadi | Tezlik oshgan bo'lsa — 1 ta qisqa signal |
| `OVER` | `v_gps > limit + tolerance` (ketma-ket 2 fiksatsiya) | Tezlik raqami `danger`, yuqori chiziq pulsatsiyasi 1 Hz | Har 2 s da qisqa signal, `NEAR` da har 1 s |
| `PASSED` | `along < −30 m` | Kartochka 1.5 s ichida yo'qoladi | Yumshoq yakuniy ton (sozlamada o'chiriladi) |

- `tolerance` sozlamada: `0, +5, +10` km/soat. **Standart: 0.**
- `speed_limit == null` bo'lsa `OVER` bosqichi yo'q; kartochkada "Chegara noma'lum".
- Ovoz faqat bosqichga **kirishda** bir marta aytiladi (OVER signallaridan tashqari).

## 5. O'rtacha tezlik uchastkasi (`AverageSpeedTracker`)

- `avg_sections`: `start_id`, `end_id`, `length_m` (yo'l bo'yicha, OSM'dan yoki admin kiritadi), `limit`.
- `AVG_START` dan `PASSED` bo'lgach: `t0`, `s = 0`. Har fiksatsiyada `s += segment` (silliqlangan).
- Ko'rsatiladi: joriy o'rtacha `s / (t − t0)`, qolgan masofa `length − s`, **ruxsat etilgan maksimal tezlik qolgan qismda**:
  ```
  v_allowed = (length − s) / (length / limit − (t − t0))
  ```
  Maxraj ≤ 0 bo'lsa → "Chegaradan oshib bo'ldi" (`danger`), aks holda `min(v_allowed, 150)`.
- Uchastka tugaydi: `AVG_END` `PASSED`, yoki `s > length × 1.3` (boshqa yo'lga burildi), yoki 60 daqiqa.
- UI: asosiy kartochka o'rniga "O'rtacha tezlik" paneli (07-hujjat).

## 6. Tashqi signal (Laser moduli)

- `LaserEvent(sensor, prfHz, strength, ts)` → `AlertEngine` darhol `LASER` ogohlantirishini beradi, **hech qanday filtr kutmasdan** (eng yuqori ustuvorlik), 6 s davom etadi, har yangi impuls paketida uzayadi.
- Ekran: butun yuqori chiziq `danger`, "Lazer" kartochkasi. Ovoz: maxsus uzluksiz ton (09-hujjat).
- Hodisa joyi serverga `MOBILE_RADAR` sifatida avtomatik xabar qilinadi (`source='laser'`, og'irlik §6.2 02-hujjat).
  - Shartlar: GPS aniqligi ≤ 30 m; oldingi avtomatik xabardan kamida 300 m yoki 5 daqiqa o'tgan; `TEST` hodisasi hech qachon yuborilmaydi; simulyatsiyada yuborilmaydi.
- `NOISE` (doimiy lidar) ogohlantirish bermaydi va xabar qilinmaydi.
- Modul ulanishi uzilsa `module_lost` bir safar har sayohatda aytiladi; qayta ulanganda `module_back`.
- O'rganish rejimidagi `RAW` paketlar outbox orqali `/v1/telemetry/laser-raw` ga 50 tadan to'plab yuboriladi (sayohat oxirida qoldig'i ham); server faqat lab qurilmalardan qabul qiladi, 403 bo'lsa paket tashlab yuboriladi.

## 7. Xatolardan himoya — nazorat ro'yxati

| Muammo | Yechim |
|---|---|
| Parallel yo'ldagi kamera | `cross` + kamera yo'nalishi sharti |
| Qarama-qarshi yo'nalish | kamera `heading` ±40° |
| Ko'prik ustida / ostidagi yo'l | `cross` + yo'nalish; qolgan holatlar uchun obyektga `layer` maydoni (OSM'dan) — keyingi versiya |
| GPS sakrashi | §1.2 tezlik filtri + 2 fiksatsiya histerezisi |
| Svetofor oldida turib qolish | To'xtaganda yangi ogohlantirish yo'q, mavjudi muzlaydi |
| Burilish oldidan kamera | `|Δ| ≤ 20°` + saqlash shartlari bilan burilgandan keyin 3 fiksatsiyada bekor |
| Tunnel | Dead reckoning 10 s |

## 8. Ishlash talablari
- `AlertEngine.onFix()` ≤ 2 ms (o'rta magnitola, Cortex-A7).
- Fiksatsiya kelgandan ekran va ovozgacha ≤ 150 ms.
- Doimiy ishlashda batareya (telefon): ≤ 4%/soat, ekran o'chiq holda.
