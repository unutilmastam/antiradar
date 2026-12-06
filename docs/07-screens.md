# 07 — Ekranlar

Barcha o'lchamlar dp, tokenlar 06-hujjatdan. **M** = magnitola, **T** = telefon.

## 0. Magnitola zichligi

Magnitolalarda `density` har xil: 1024×600 px ekran 160 dpi da 1024×600 dp, 240 dpi da 683×400 dp bo'ladi. Shuning uchun:
- Etalon: **M-standart** = landscape, ekran balandligi ≥ 480 dp.
- **M-ixcham** = landscape, balandlik < 480 dp → magnitola o'lchamlari × 0.8 (shrift ham), `touch.min` 56 dp dan kam bo'lmaydi.
- Tartib (layout) qat'iy piksellarda emas — foizlar va `weight` bilan, quyidagi minimal/maksimal chegaralar bilan.

## 1. Drive ekrani (asosiy)

### 1.1 Magnitola (landscape)
```
┌───────────────────────────────────────────────────────────────────────┐
│ ● GPS 12   ◦ Modul   ↻ Bugun 09:14                          [mute]        │ StatusStrip 40
├━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┤ AlertBar 3 (faqat alertda)
│                          │ ┌───────────────────────────────────────┐  │
│                          │ │ [ikonka 48]  Tezlik kamerasi   (70)   │  │
│          87              │ │                                       │  │ AlertCard
│        km/soat           │ │  420 m                                │  │
│                          │ │  ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬░░░░░░░               │  │
│                          │ └───────────────────────────────────────┘  │
│                          │  [ik]  Ko'chma radar        1.2 km   (60)   │ UpcomingList
│                          │  [ik]  Svetofor kamerasi    1.9 km   (70)   │
├──────────────────────────┴────────────────────────────────────────────┤
│ [ Xarita ]   [        + Xabar berish        ]   [ Ovoz ]  [ Sozlama ]│ ActionBar 96
└───────────────────────────────────────────────────────────────────────┘
```
| Element | Qiymatlar |
|---|---|
| Chekka bo'shliq | 24 dp chap/o'ng, 16 dp yuqori/past |
| StatusStrip | balandlik 40, `caption`, `text.secondary`; elementlar orasi 24; o'ng tomonda faqat holat ikonkalari (ovoz o'chirilgan bo'lsa) |
| Chap ustun (tezlik) | kenglik 38% (min 280, maks 420), markazda `SpeedReadout`: `num.hero` + ostida `km/soat` (`label`, `text.secondary`, 4 dp oraliq) |
| Ustunlar ajratgichi | 1 dp `border.subtle`, vertikal, yuqori va pastdan 16 dp qisqa |
| O'ng ustun | qolgan kenglik, ichki chap bo'shliq 24 |
| AlertCard | `bg.raised`, radius 12, chegara 3 dp holat rangi, ichki bo'shliq 20 |
| ActionBar | balandlik 96, tugmalar 72 dp, oraliq 16; "Xabar berish" `Primary` va qolganlarning 2 barobar kengligi; qolganlari `Secondary`, ikonka 24 + matn |

### 1.2 Telefon (portrait)
```
┌──────────────────────────────┐
│ ● GPS 12   ◦ Modul       [mute]  │ 32
├━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┤
│                              │
│             87               │ num.hero 96
│           km/soat            │
│                              │
│ ┌──────────────────────────┐ │
│ │ [32] Tezlik kamerasi (70)│ │ AlertCard
│ │ 420 m                    │ │
│ │ ▬▬▬▬▬▬▬▬▬▬░░░░           │ │
│ └──────────────────────────┘ │
│ [ik] Ko'chma radar  1.2 km   │
│                              │
├──────────────────────────────┤
│ [Xarita] [+ Xabar] [Ovoz] [⚙]│ 88 (tugmalar 72)
└──────────────────────────────┘
```
- Tezlik bloki ekran balandligining 30%i, vertikal markazda.
- Telefon landscape → magnitola tartibi, telefon shrift shkalasi bilan.
- Drive ekranida ekran o'chmaydi (`FLAG_KEEP_SCREEN_ON`, sozlamada).

### 1.3 AlertCard tuzilmasi
| Qator | Tarkib |
|---|---|
| 1 | `CameraTypeIcon` (M 48 / T 32), 12 dp oraliq, tur nomi (`title`), o'ng chetda `SpeedLimitSign` (M 104 / T 72) |
| 2 | `DistanceReadout`: raqam `num.large` + birlik `label` (`m` < 1000, aks holda `1.2 km`, bir kasr). 10 m qadam bilan yaxlitlanadi (< 100 m da 5 m) |
| 3 | Progress chizig'i: balandlik 4, radius 2, yo'lak `bg.inset`, to'ldirish holat rangi; `1 − along/L` |
| 4 (ixtiyoriy) | Teglar (`caption`, `bg.overlay`, radius 4, 4×8 bo'shliq): "Tasdiqlanmagan", "2 haydovchi xabar berdi · 14 daq", "Bu yerda ko'pincha radar turadi" |

Holatlar:
| Bosqich | Chegara | Tezlik raqami | AlertBar |
|---|---|---|---|
| APPROACH | `state.caution` | `text.primary` | `state.caution`, doimiy |
| NEAR | `state.caution` | `text.primary` | `state.caution`, doimiy; masofa raqami `num.hero` ga kattalashadi (M) |
| OVER | `state.danger` | `state.danger` | `state.danger`, `motion.pulse` |
| PASSED | chegara `border.subtle` ga o'tadi, 1.5 s dan keyin kartochka `motion.exit` | — | yo'qoladi |
| Jonli voqea (`MOBILE_RADAR`) | yuqoridagidek + ikonka `state.info` rangida | | |

### 1.4 Bo'sh holat (IDLE)
O'ng ustunda, vertikal markazda, chapga tekislangan:
- `body`, `text.secondary`: "Oldinda kamera yo'q"
- `caption`, `text.tertiary`: "Bazada 4 812 obyekt · bugun 09:14 da yangilandi"
Hech qanday illyustratsiya yo'q.

### 1.5 Xato holatlari
| Holat | Ko'rinish |
|---|---|
| GPS yo'q / zaif (> 5 s) | Tezlik o'rnida "—", StatusStrip'da GPS nuqtasi `state.caution`, o'ng ustunda: "GPS signali yo'q. Ochiq joyga chiqing yoki antennani tekshiring." |
| Baza hali yuklanmagan (birinchi ishga tushish, internet yo'q) | "Baza yuklanmagan" + `Primary` "Qayta urinish". Jonli GPS va laser modul baribir ishlaydi |
| Ruxsat olinmagan | Tegishli onboarding qadamiga olib boruvchi kartochka |

## 2. O'rtacha tezlik paneli (`AverageSpeedPanel`)
AlertCard o'rnida chiqadi:
```
┌───────────────────────────────────────────┐
│ [ik] O'rtacha tezlik uchastkasi     (70)  │
│                                           │
│  O'rtacha          Qoldi      Ruxsat      │  caption, text.secondary
│  68 km/soat        3.1 km     74 km/soat  │  num.medium
│  ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬░░░░░░░░░░░░░             │
└───────────────────────────────────────────┘
```
- 3 ustun teng kenglikda. "O'rtacha" qiymati chegaradan oshsa `state.danger`, chegaraning 95–100% oralig'ida `state.caution`.
- "Ruxsat" — qolgan qismda o'rtachani buzmaslik uchun maksimal tezlik (03, §5).

## 3. Lazer ogohlantirishi
- AlertCard: chegara va AlertBar `state.danger` (pulsatsiyasiz, doimiy — bu eng yuqori daraja).
- Qator 1: `ic_laser` + "Lazer" + o'ngda sensor: "Old" / "Orqa" (`label`).
- Qator 2: `body`: "Tezlikni kamaytiring".
- Boshqa barcha kartochkalar ustidan chiqadi, 6 s, yangi signal bilan uzayadi.

## 4. Overlay (navigator ustida)
| Holat | O'lcham (M / T) | Tarkib |
|---|---|---|
| Yig'ilgan (IDLE) | 72×72 / 64×64 | Joriy tezlik `num.small`, ostida 6 dp `StatusDot` (GPS) |
| Ogohlantirish | 320×96 / 280×88 | Chapda `CameraTypeIcon` 32, masofa `num.medium` + birlik, o'ngda `SpeedLimitSign` 64/56. Chegara 2 dp holat rangi |
| O'rtacha tezlik | 320×96 / 280×88 | "O'rt. 68" `num.medium` + "Ruxsat 74" `caption` + belgi |

- Fon `bg.overlay`, shaffoflik 96%, radius 12, chegara 1 dp `border.subtle` (IDLE).
- Sudrash mumkin; qo'yib yuborilganda yaqin vertikal chetga yopishadi (12 dp chekka), `motion.base`. Pozitsiya saqlanadi (ekran yo'nalishi bo'yicha alohida).
- Bosish → ilovani ochadi. 600 ms uzoq bosish → shu safar uchun yashirish (toast: "Overlay yashirildi").
- Ilova oldingi planda bo'lsa overlay ko'rinmaydi.

## 5. Xabar berish (Report)
**Muhim:** "Xabar berish" bosilgan lahzada koordinata, yo'nalish va tezlik saqlanadi (02, §4.1).

- T: pastdan sheet (balandlik avtomatik, radius 12 yuqori burchaklarda). M: o'ng tomondan panel, kenglik 440, to'liq balandlik.
- Yuqorida 2 dp progress chizig'i: 8 s teskari hisob (`text.tertiary`).
- Sarlavha `title`: "Nima ko'rdingiz?"
- 2×2 plitkalar, oraliq 12 (T) / 16 (M); plitka balandligi 112 (T) / 136 (M); `Secondary` uslubi; ichida yuqori chapda ikonka 32, pastki chapda nom `body.strong`:
  1. Ko'chma radar — `ic_radar_mobile`
  2. Statsionar kamera — `ic_cam_speed`
  3. YPX posti — `ic_police_post`
  4. Boshqa kamera — `ic_cam_lane` → keyingi qadamda: Svetofor / Yo'lak / To'xtash chizig'i / O'rtacha tezlik (faqat tezlik < 5 km/soat bo'lganda ochiladi, aks holda "Statsionar kamera" deb yuboriladi)
- 8 s ichida tanlanmasa → **"Ko'chma radar"** sifatida yuboriladi (harakatda eng ko'p kerak bo'ladigan tur; vaqtinchalik, xato bo'lsa zarari kam).
- Yuborilgach toast (pastda, 5 s): "Yuborildi" + `Ghost` tugma "Bekor qilish".

## 6. Tasdiqlash paneli (`VerifyPrompt`)
- Ekranning pastki qismida, ActionBar ustida, to'liq kenglik, balandlik 104 (M) / 96 (T), `bg.overlay`, yuqori chegara 1 dp `border.strong`.
- Chapda: kamera turi ikonka 32 + `body.strong` "Bu yerda kamera bormidi?" + `caption` tur nomi.
- O'ngda 2 tugma 72 dp balandlik, 160 dp kenglik: `Secondary` "Yo'q", `Primary` "Ha". Oraliq 16.
- T: 411 dp kenglikda matn yonida 2 × 160 dp tugma sig'maydi, shuning uchun tugmalar matn ostida, teng kenglikda (balandlik ≥ 96).
- Yuqori chetda 8 s teskari hisob chizig'i 2 dp. Javobsiz — yopiladi, hech narsa yuborilmaydi.
- Overlay rejimida: overlay 320×120 ga kengayadi, xuddi shu 2 tugma (56 dp).

## 7. Xarita
- MapLibre, vektor tayllar (OpenFreeMap — tanlov sababi 01-hujjat §2.4.1). Style JSON `assets/map/ogoh-dark.json`, `ogoh-light.json`.
- Xarita uslubi: monoxrom, OGOH brendi. Qorong'i: suv `#0E141B`, yer `#0A0C0F`, yo'llar `#252A31` (magistral `#323843`), yozuvlar `#6B7480`. POI va relyef **o'chirilgan**.
- **3D:** binolar hajmli (`fill-extrusion`, 15-zoomdan), "Kuzatish" rejimida kamera mashina orqasidan 50° qiyalikda, xarita harakat yo'nalishiga buriladi. Sozlama "3D xarita": `Avto / Yoqilgan / O'chirilgan`. `Avto` — telefon va 64-bit magnitolada yoqilgan, 32-bit (armeabi-v7a) yoki `isLowRamDevice` magnitolada o'chirilgan (Cortex-A7 da 3D binolar 30 fps ni ushlab turmaydi). 3D o'chganda qiyalik ham 0°.
- Markerlar: 28 dp doira `bg.raised` + 1 dp `border.strong` + ichida tur ikonkasi 16. Kamera yo'nalishi: markerdan chiquvchi 40° sektor, radius 36 dp, `text.secondary` 35% shaffoflik. STALE: chegara punktir. Jonli: ikonka `state.info`.
- 13-zoomdan pastda markerlar klasterlanadi (doira + son, `caption`).
- Foydalanuvchi: 24 dp strelka `fill.primary`, 1.5 dp `bg.base` konturi.
- Boshqaruv: o'ng pastda vertikal guruh — "Markazlash" (`locate-fixed`), M da qo'shimcha `+`/`−`; har biri 56 (T) / 72 (M) kvadrat, `Secondary`, radius 8, oraliq 8.
- Markerni bosish → sheet: tur (`title`), chegara belgisi 48, "Ishonch: yuqori / o'rta / past" (`conf` ≥0.85 / ≥0.7 / qolgan), "Oxirgi tasdiq: 3 kun oldin", manba (OSM / haydovchilar). Tezlik < 5 km/soat bo'lsa "Bor" / "Yo'q" tugmalari.
- Pastki chap burchakda `caption`: "© OpenStreetMap contributors".

## 8. Sozlamalar
Bitta ro'yxat, bo'limlar `overline` sarlavha bilan, qator 56 (T) / 72 (M). M da ikki panelli: chapda bo'limlar (kenglik 320), o'ngda tarkib.

| Bo'lim | Elementlar |
|---|---|
| Ogohlantirish | Ruxsat etilgan oshish: segment `0 / +5 / +10`; Turlar: har tur uchun switch; Ovoz rejimi: segment `Ovozli / Faqat signal`; O'tgandan keyin ton: switch |
| Ovoz | Balandlik: slider; Navigator ovozini pasaytirish: switch |
| Ekran | Mavzu: segment `Avto / Qorong'i / Yorug'`; Tunda xiralashtirish: switch; Speedometrga moslash: `0…+10%` stepper; Qurilma turi: segment `Avto / Telefon / Magnitola`; Ekranni o'chirmaslik: switch |
| Overlay | Yoqish: switch; O'lcham: segment `Kichik / Standart` |
| Laser modul | → Modul ekrani (qatorda holat: "Ulangan" + `StatusDot`) |
| Kamera bazalari | → Bazalar ekrani: mamlakatlar ro'yxati (nomi, kameralar soni, hajmi, "Siz shu yerdasiz" belgisi); har qatorda `Yuklash` / `Yangilash` / `O'chirish`. Yuklangan baza telefonda saqlanadi va internetsiz ishlaydi; kamida bitta baza qoladi |
| Ma'lumotlar | Bazani yaxshilashga yordam berish (telemetriya): switch + 2 qator izoh; Tasdiqlash so'rovlari: switch; Bazani yangilash: tugma + "Oxirgi: bugun 09:14 · v18342" |
| Ilova | Avto-start: switch; Yangilanishlar: qator; Ilova haqida: versiya, litsenziyalar, OSM atributsiyasi |

## 9. Laser modul ekrani
| Holat | Tarkib |
|---|---|
| Ulanmagan | Ikonka 32 `bluetooth`, `title` "OGOH Laser moduli", `body` 2 qator izoh, `Primary` "Modulni qidirish" |
| Qidirilmoqda | Ro'yxat: topilgan modullar (nom, signal kuchi `caption`), har biri 72 dp qator; pastda `caption` "Modul yoqilganiga ishonch hosil qiling" |
| Ulangan | Holat qatorlari: Holat ("Ulangan", `StatusDot` ok); Sezgirlik: segment `Past / O'rta / Yuqori`; Kuchlanish "12.4 V"; Firmware "1.0.2" + `Ghost` "Yangilash"; `Secondary` "Sinov signali"; `Ghost` (danger matn) "Modulni unutish" |

## 10. Onboarding (ruxsatlar)
5 ta qadam, har biri alohida ekran, bir xil tartib:
```
┌──────────────────────────────┐
│ 1 / 5                        │ caption, text.tertiary
│                              │
│ [ikonka 32]                  │
│ Joylashuvga ruxsat           │ title
│ OGOH kameraga qancha qolganini│ body, text.secondary, maks 3 qator
│ bilish uchun GPS'dan doim    │
│ foydalanadi.                 │
│                              │
│                              │
│ [      Ruxsat berish       ] │ Primary 52 / 72
│ [         Keyinroq         ] │ Ghost
└──────────────────────────────┘
```
Qadamlar: 1) Aniq joylashuv, 2) Fonda joylashuv ("Har doim"), 3) Bildirishnomalar (Android 13+), 4) Boshqa ilovalar ustida ko'rsatish (overlay), 5) Batareya optimallashtirishdan chiqarish + telemetriya roziligi (switch, standart yoqilgan, izoh bilan).
Kirish ekrani yo'q, "Xush kelibsiz" yo'q — ilova birinchi ochilishda to'g'ridan-to'g'ri 1-qadam.

## 11. Bildirishnoma (foreground service)
- Kanal: "Haydash rejimi", ahamiyati LOW (ovozsiz).
- Matn: "OGOH faol · 87 km/soat" yoki "Oldinda: Tezlik kamerasi · 420 m". Har 2 s dan ko'p yangilanmaydi.
- Amal: "To'xtatish".
- Kichik ikonka: `ic_stat_ogoh` — oq monoxrom, 24 dp, logotip belgisi.
