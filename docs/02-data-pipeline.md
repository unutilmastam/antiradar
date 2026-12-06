# 02 — Baza qanday avtomatik to'ladi

Hech kim ko'chama-ko'cha yurib kamera yig'maydi. Baza 3 ta manbadan avtomatik to'ladi, har bir nuqta **ishonch bali** (`confidence`, 0…1) oladi. Haydovchiga faqat yetarli ishonchli nuqtalar haqida ogohlantirish beriladi.

## 1. Obyekt turlari

| `type` | Nomi (UI) | Doimiy/vaqtinchalik | Yo'nalishli |
|---|---|---|---|
| `SPEED_FIXED` | Tezlik kamerasi | doimiy | ha |
| `AVG_START` / `AVG_END` | O'rtacha tezlik boshi / oxiri | doimiy | ha |
| `RED_LIGHT` | Svetofor kamerasi | doimiy | ha |
| `LANE` | Yo'lak kamerasi (avtobus yo'lagi, chiziq) | doimiy | ha |
| `STOP_LINE` | To'xtash chizig'i kamerasi | doimiy | ha |
| `MOBILE_RADAR` | Ko'chma radar ("uchoyoq", mashinadagi radar) | vaqtinchalik, TTL 3 soat | ixtiyoriy |
| `POLICE_POST` | YPX posti | doimiy | yo'q |
| `DUMMY` | Soxta / ishlamaydigan kamera | doimiy | ha |

Har bir doimiy obyekt maydonlari: `lat`, `lng`, `heading` (kamera nazorat qiladigan harakat yo'nalishi, 0–359°, `null` = ikki tomon), `speed_limit` (km/soat, `null` = noma'lum), `type`, `confidence`, `status`, `sources[]`.

## 2. Holatlar (status)

```
          ┌──────────── yangi signal ────────────┐
          ▼                                      │
   ┌────────────┐  conf ≥ 0.70  ┌────────┐  conf < 0.35  ┌────────┐
   │ CANDIDATE  │ ────────────► │ ACTIVE │ ────────────► │ STALE  │
   └────────────┘               └────────┘               └────────┘
          │ conf < 0.15             ▲  conf ≥ 0.70           │ conf < 0.15
          ▼                         └────────────────────────┘ ▼
   ┌────────────┐                                         ┌─────────┐
   │ REJECTED   │                                         │ REMOVED │
   └────────────┘                                         └─────────┘
```

- `CANDIDATE` — ogohlantirilmaydi, faqat tasdiqlash so'rovi beriladi (§5).
- `ACTIVE` — to'liq ogohlantirish.
- `STALE` — ogohlantiriladi, lekin UI'da "tasdiqlanmagan" belgisi bilan; tasdiqlash so'rovi beriladi.
- `REMOVED`/`REJECTED` — mijozlarga yuborilmaydi, 180 kun arxivda turadi (qayta paydo bo'lsa tarix hisobga olinadi).
- Admin istalgan holatni qo'lda o'rnatishi mumkin (`locked=1` bo'lsa avtomatik o'zgarmaydi).

## 3. Manba A — OpenStreetMap importi

- Cron `osm-import`, tunda har 10 daqiqada (02:00–04:50), har safar **bitta hudud**: eng uzoq vaqt yangilanmagan (`osm_imports`). Hudud = mamlakat (`COUNTRIES` sozlamasi, standart `UZ,RU,KZ,KG,TJ`) yoki katta mamlakatning bo'lagi: Rossiya federatsiya subyektlari guruhlariga (`ISO3166-2`, 10 guruh: Moskva, Moskva viloyati, ... Uzoq Sharq) bo'linadi: butun Rossiya chegarasi bo'yicha Overpass so'rovi 45 s ga sig'maydi (CI'da tekshirildi), birlashtirish ham 50 s (04 §1) va shared hosting xotirasiga sig'maydi. Hudud kuniga ko'pi bilan 1 marta yangilanadi; xato bo'lsa 30 daqiqadan keyin qayta.
- Overpass so'rovi (mamlakat chegarasi `area["ISO3166-1"="<cc>"]`, guruh uchun `area["ISO3166-2"~"^(RU-MOW|...)$"]`):
  - `node["highway"="speed_camera"]`
  - `relation["type"="enforcement"]["enforcement"~"maxspeed|average_speed|traffic_signals"]` (+ `device`, `from`, `to` a'zolari)
- Xaritalash: `maxspeed` → `speed_limit`, `direction` → `heading`, `enforcement=average_speed` → `AVG_START`/`AVG_END` juftligi + `avg_sections` yozuvi.
- Birlashtirish: mavjud nuqtadan **25 m** ichida va yo'nalishi ±45° bo'lsa — yangilash, aks holda yangi nomzod.
- Boshlang'ich ishonch: `0.70` → keyingi `score` ishida ACTIVE. OSM'dagi kameralarni xaritachilar qo'lda kiritgan va ular odatda to'g'ri; `0.60` bilan boshlansa, yangi serverda baza kamida 5 kun bo'sh turardi (kunlik `+0.02`). Xato nuqtalar "Yo'q" ovozlari (§6.2) va OSM'dan yo'qolish jarimasi bilan tushadi.
- OSM'dan yo'qolgan nuqta darhol o'chirilmaydi: `-0.10` jarima, keyin odatdagi tasdiqlash jarayoni. "Yo'qolgan" faqat shu hududdan kelgan obyektlar orasida tekshiriladi (`cameras.osm_area`).
- Har obyektning `country` maydoni bor: OSM'dan kelganda hudud mamlakati; haydovchi xabari yoki passiv nomzodda — ~50 km ichidagi eng yaqin kameraning mamlakati, u ham bo'lmasa taxminiy bbox. Mijozga baza mamlakat bo'yicha paketlarda beriladi (04 §3.2a).

## 4. Manba B — Haydovchilar yuborgan nuqtalar

### 4.1 Xabar berish
- Haydovchi "Xabar berish" tugmasini bosadi → **koordinata, yo'nalish va tezlik tugma bosilgan lahzada olinadi** (sheet ochilganda, tur tanlanganda emas — mashina bu orada 50–100 m yuradi).
- Turni tanlash: 1 ta bosish (07-hujjat, §5). 8 soniyada tanlanmasa → `MOBILE_RADAR` deb yuboriladi (harakatda eng ko'p kerak bo'ladigan tur, vaqtinchalik — xato bo'lsa zarari kam).
- 5 soniyalik "Bekor qilish" imkoniyati, keyin navbatga tushadi.
- Ovozli variant (keyingi versiya): rul tugmasi orqali.

### 4.2 Serverda qayta ishlash
`MOBILE_RADAR` va `POLICE_POST` xabarlari jonli qatlamga boradi (§4.3); `POLICE_POST` 40 m ichida doimiy post (`cameras`) bo'lsa — o'sha obyektga qo'shiladi. Qolgan turlar quyidagicha:
1. Yaqin obyekt qidiriladi: doimiylar uchun 40 m, `MOBILE_RADAR` uchun 150 m, yo'nalish ±45°.
2. Topilsa → shu obyektga `+w` qo'shiladi (`w` — §6 formula).
3. Topilmasa → yangi `CANDIDATE`, boshlang'ich `conf = 0.30 × trust`.
4. Bir qurilmadan bir obyektga 24 soat ichida faqat 1 ta signal hisobga olinadi.

### 4.3 Jonli voqealar (ko'chma radar, YPX)
- `MOBILE_RADAR` 1 ta xabardanoq jonli qatlamga chiqadi (`trust ≥ 0.4` bo'lsa), "1 haydovchi xabar berdi" belgisi bilan.
- TTL: 3 soat. Har "Hali shu yerda" tasdig'i TTL'ni +2 soat uzaytiradi (maks. 8 soat). 2 ta "Yo'q" → darhol o'chadi.
- Bir joyda 30 kun ichida ≥ 5 marta ko'chma radar bo'lsa → `hotspot` belgisi (UI: "Bu yerda ko'pincha radar turadi").

## 5. Manba C — Passiv aniqlash (tormozlash tahlili)

Bu — baza haydovchi hech narsa bosmasa ham o'sishining asosiy usuli. Haydovchilar kamera oldida bir xil joyda sekinlashadi.

### 5.1 Qurilmada: BrakeDetector (`:engine:brake`)
Voqea **qayd qilinadi**, agar quyidagilarning barchasi bajarilsa:
| Shart | Qiymat |
|---|---|
| Kirish tezligi `v0` (oxirgi 10 s median) | ≥ 45 km/soat |
| Pasayish | `v_min ≤ 0.85 × v0` va `v0 − v_min ≥ 10 km/soat` |
| Pasayish masofasi | ≤ 400 m |
| `v_min` | ≥ 20 km/soat (pastrog'i — svetofor, tirbandlik, "lejachiy politseyskiy") |
| Tiklanish | 600 m ichida tezlik `≥ v_min + 8` ga qaytadi |
| Yo'nalish o'zgarishi voqea davomida | ≤ 20° (burilish emas) |
| GPS aniqligi | ≤ 15 m butun voqea davomida |
| Ma'lum ACTIVE kamera 120 m ichida | **yo'q** (ma'lumlari uchun alohida "o'tish" hisobi yuboriladi) |

Qayd qilinadigan maydonlar: `lat`, `lng` (eng past tezlik nuqtasi), `heading`, `v0`, `v_min`, `v1`, `ts` (soatgacha yaxlitlanadi), `accuracy`.

### 5.2 O'tish hisoblari (nisbat uchun)
Sekinlashish ko'pmi yoki kammi — bilish uchun "qancha mashina sekinlashmasdan o'tdi" ham kerak. Qurilma marshrut bo'yicha har 50 m da `cell = geohash7 + heading_bucket(8 ta 45° sektor)` hisobini yuritadi va kuniga 1 marta **faqat hisoblarni** yuboradi (`{cell: count}`), vaqt va tartib yo'q. Bu marshrutni tiklashga imkon bermaydi.

### 5.3 Serverda: cron `cluster` (har 10 daqiqa)
1. Oxirgi 30 kundagi `brake_events` → katakchalar: 30 m to'r + yo'nalish sektori.
2. Qo'shni katakchalar birlashtiriladi (DBSCAN-ga o'xshash, `eps = 35 m`, yo'nalish ±30°).
3. Klaster **nomzod** bo'ladi, agar:
   - mustaqil qurilmalar soni `n_dev ≥ 8`;
   - `ratio = n_brake_passes / n_total_passes ≥ 0.35` (o'tish hisoblari §5.2 dan);
   - kamida 3 xil kunda kuzatilgan;
   - klaster radiusi (nuqtalarning 80%i) ≤ 45 m.
4. Svetofor filtri: OSM'da `highway=traffic_signals` 60 m ichida bo'lsa (svetoforlar haftalik `osm-signals` jobi bilan alohida jadvalga yuklanadi — kamera importi kichik va tez qolishi uchun) → `ratio ≥ 0.55` talab qilinadi va tur `RED_LIGHT` taxmin qilinadi.
5. Tezlik chegarasi taxmini: `v_min` qiymatlari 40/50/60/70/80/90/100 ga yaqin to'plansa (mod ±5), eng ko'p uchragan qiymat `speed_limit_guess`.
6. Passiv nomzod ishonchi: `conf = min(0.45, 0.15 + 0.03 × n_dev)` — **passiv signal yolg'iz ACTIVE qila olmaydi**, odam tasdig'i kerak. Nomzod `cameras` jadvaliga `CANDIDATE` (flag `8 passive`) sifatida yoziladi, shu sababli `/v1/live` orqali haydovchilardan tasdiq so'raladi. 40 m ichida mos obyekt bo'lsa, yangisi ochilmaydi: unga kuniga bir marta `+0.03` (0.45 gacha).

## 6. Ishonch modeli

### 6.1 Qurilma ishonchi (`trust`, 0.1…1.0)
- Boshlang'ich: `0.5`.
- Xabari keyinchalik ACTIVE bo'lsa: `+0.05`. REJECTED bo'lsa: `−0.10`.
- Ovozi ko'pchilik bilan mos: `+0.01`; zid: `−0.02`.
- 24 soatda > 20 ta xabar → vaqtincha `0.1` (spam).
- Admin qo'lda o'rnatishi mumkin.

### 6.2 Signal og'irliklari
| Signal | `Δconf` |
|---|---|
| Yangi xabar (shu obyektga) | `+0.20 × trust` |
| "Ha, bor" ovozi | `+0.40 × trust` |
| "Yo'q" ovozi | `−0.20 × trust` |
| OSM'da mavjud (kuniga, maks. 1 marta) | `+0.02` |
| Passiv klaster yangilandi | `+0.03` (maks. 0.45 gacha) |
| Laser moduli shu nuqtada signal berdi | `+0.10` |

Qiymat har doim `[0, 1]` oralig'ida cheklanadi.

"Ha" og'irligi: yangi xabar nomzodni `0.30 × 0.5 = 0.15` da boshlaydi; 3 ta yangi qurilmaning (trust 0.5) "Ha" ovozi `3 × 0.20 = 0.60` qo'shib `0.75 ≥ 0.70` ga yetkazadi — 3 kishi tasdiqlasa kamera faollashadi (10-roadmap 6-bosqich mezoni). Ikkitasi yetmaydi (`0.55`). Oldingi `+0.15` bilan 3 ta "Ha" faqat `0.60` berardi.

### 6.3 Eskirish (cron `decay`, har soat)
- ACTIVE obyekt 60 kun hech qanday ijobiy signal olmasa: har kuni `−0.01`.
- Misol: `conf = 0.90` bo'lgan kamera olib tashlansa, 60 + 55 = ~115 kunda STALE (`< 0.35`) ga tushadi. Undan oldin ham "Yo'q" ovozlari uni tezroq tushiradi: `trust = 0.5` bo'lgan 6 ta "Yo'q" = `−0.60`.
- `MOBILE_RADAR` eskirmaydi — u TTL bilan o'chadi (§4.3).

## 7. Tasdiqlash so'rovi (haydovchidan)

Haydovchi CANDIDATE yoki STALE nuqtadan o'tganda:
- Nuqtadan **o'tib bo'lgandan keyin** 30–80 m da, tezlik ≤ 110 km/soat bo'lsa.
- Ekranning pastida 8 soniyalik panel: "Bu yerda kamera bormidi?" — ikki katta tugma **Ha** / **Yo'q**. Javob bermasa — hech narsa yuborilmaydi.
- ACTIVE nuqtalar ham tanlab tekshiriladi: server har ACTIVE obyekt uchun kuniga ~5 ta tasodifiy qurilmaga so'rov "bayrog'ini" beradi (`/v1/live` javobida `verify_ids`). Shu orqali olib tashlangan kameralar tez aniqlanadi.
- Bir safarda (dvigatel yonishidan o'chishigacha) maksimum 3 ta so'rov. Ketma-ket 2 ta so'rov orasida ≥ 3 daqiqa.
- Sozlamada o'chirib qo'yiladi.

## 8. Mijozga tarqatish
- Faqat `ACTIVE`, `STALE` va jonli voqealar yuboriladi.
- Har o'zgarish global `version` raqamini oshiradi (`cameras.version` = `MAX`+1).
- Cron `snapshot-build` (har 10 daqiqa, faqat o'zgarish bo'lsa): to'liq snapshot `.json.gz`. Delta (oxirgi 2000 versiya) so'rov paytida `cameras.version` bo'yicha olinadi (04 §3.3).
- Format va endpointlar: 04-hujjat.

## 9. Sifat ko'rsatkichlari (admin panelda)
- ACTIVE obyektlar soni (viloyatlar bo'yicha).
- O'rtacha yoshi (oxirgi ijobiy signaldan beri kunlar).
- Nomzoddan ACTIVE ga o'tish vaqti (median).
- "Yo'q" ovozlari ulushi ACTIVE obyektlarda (maqsad < 5%).
