# 06 — Dizayn tizimi

Modul: `:core:designsystem`. Bu hujjatdagi har bir qiymat — token. Kodda faqat tokenlar ishlatiladi.

## 0. Falsafa

OGOH — asbob, o'yinchoq emas. Yaxshi avtomobil asbob paneli kabi: tinch, kontrastli, bir qarashda o'qiladi.

**Qoidalar:**
1. **Rang = ma'no.** Neytral kulranglar — tuzilma. Sariq — diqqat. Qizil — xavf. Yashil — faqat "hammasi joyida" holat indikatori (kichik nuqta), hech qachon katta yuza emas.
2. **Raqam — qahramon.** Tezlik va masofa ekrandagi eng katta elementlar. Qolgan hamma narsa ularga xizmat qiladi.
3. **Chegara bilan ajratish, soya bilan emas.** Qorong'i mavzuda soya yo'q; qatlamlar fon rangi va 1 dp chegara bilan ajratiladi.
4. **Bir ekran — bitta urg'u.** Bir vaqtda faqat bitta element "baqiradi".
5. **Harakat — ma'lumot uchun.** Animatsiya faqat holat o'zgarganini bildiradi. Bezak uchun animatsiya yo'q.

**"AI yasagan" ko'rinishning belgilari — taqiqlangan:**
- Binafsha/ko'k gradientlar, rangli fon "blob"lari, neon porlash.
- Glassmorphism (blur + shaffof kartochka).
- 20–32 dp li juda yumaloq kartochkalar, "pill" tugmalar hamma joyda.
- Har sarlavha oldida emoji yoki rangli ikonka doirasi.
- Ma'nosiz 3D illyustratsiyalar, "Welcome!" ekranlari.
- Bir xil og'irlikdagi ko'p kartochkalar grid'i (dashboard sindromi).
- Sarlavhalarda Title Case va undov belgilari.

## 1. Ranglar

### 1.1 Qorong'i mavzu (standart; magnitolada doim)
| Token | Hex | Ishlatilishi |
|---|---|---|
| `bg.base` | `#0A0C0F` | Ekran foni |
| `bg.raised` | `#12151A` | Kartochka, panel, sheet |
| `bg.overlay` | `#181C22` | Bosilgan holat, menyu, overlay paneli |
| `bg.inset` | `#07080A` | Ichki maydon (input, progress yo'lagi) |
| `border.subtle` | `#20252D` | Kartochka chegarasi, ajratgich |
| `border.strong` | `#2E353F` | Fokus bo'lmagan input, ikkinchi darajali tugma chegarasi |
| `text.primary` | `#EDF0F3` | Asosiy matn, raqamlar |
| `text.secondary` | `#98A1AC` | Izohlar, birliklar ("km/soat", "m") |
| `text.tertiary` | `#5D6672` | O'chirilgan, placeholder |
| `text.inverse` | `#0A0C0F` | Yorug' yuzadagi matn |
| `fill.primary` | `#EDF0F3` | Asosiy tugma foni (oq tugma, qora matn) |
| `fill.pressed` | `#C9CED4` | Asosiy tugma bosilganda |
| `state.caution` | `#F2A93B` | Ogohlantirish (APPROACH) |
| `state.caution.bg` | `#2A2011` | Caution fon tinti (faqat kichik yuzalar) |
| `state.danger` | `#F04438` | Oshib ketgan tezlik, lazer |
| `state.danger.bg` | `#2D1311` | Danger fon tinti |
| `state.ok` | `#3CCB7F` | Status nuqtasi (GPS yaxshi, modul ulangan) |
| `state.info` | `#5EA2F7` | Jonli voqea (ko'chma radar) belgisi, havolalar |
| `sign.ring` | `#E0322B` | Tezlik chegarasi belgisi halqasi (yo'l belgisi standarti) |
| `sign.face` | `#FFFFFF` | Belgi yuzasi |
| `sign.text` | `#0A0C0F` | Belgi raqami |
| `bg.scrim` | `#000000` 60% | Modal sheet ortidagi qoplama (blur yo'q) |

### 1.2 Yorug' mavzu (faqat telefon, kunduzi, ixtiyoriy)
| Token | Hex |
|---|---|
| `bg.base` | `#F5F6F8` |
| `bg.raised` | `#FFFFFF` |
| `bg.overlay` | `#ECEEF1` |
| `bg.inset` | `#E6E8EC` |
| `border.subtle` | `#E1E4E8` |
| `border.strong` | `#C8CDD3` |
| `text.primary` | `#0E1116` |
| `text.secondary` | `#59626E` |
| `text.tertiary` | `#9AA2AC` |
| `text.inverse` | `#FFFFFF` |
| `fill.primary` | `#0E1116` |
| `fill.pressed` | `#2A3038` |
| `state.caution` | `#A86400` |
| `state.caution.bg` | `#FDF1DC` |
| `state.danger` | `#D92D20` |
| `state.danger.bg` | `#FDE7E5` |
| `state.ok` | `#15803D` |
| `state.info` | `#2E6FD8` |
| `bg.scrim` | `#0E1116` 40% |

`sign.*` ikkala mavzuda bir xil. 1-bosqichda o'zgartirildi: `state.caution` `#C77A00` → `#A86400` va `state.ok` `#16A34A` → `#15803D`, chunki eski qiymatlar oq kartochkada 3.4:1 va 3.3:1 bo'lib, §1.3 dagi 4.5:1 talabiga yetmasdi (yangilari 4.7:1 va 5.0:1). `text.secondary` `#5B6470` → `#59626E` (oq fonda 5.997:1 edi, 6:1 talab; yangisi 6.18:1). Yetishmagan tokenlar (`text.inverse`, `*.bg`, `bg.scrim`) qo'shildi. Kontrast `:core:designsystem` unit testida tekshiriladi.

### 1.3 Kontrast talablari
- `text.primary` / `bg.base`: ≥ 15:1. `text.secondary` / `bg.raised`: ≥ 6:1.
- Holat ranglari kartochka fonida ≥ 4.5:1.
- Rang **yagona** signal bo'lmaydi: har holat ikonka/matn bilan ham ifodalanadi (rangni ajratmaydigan haydovchilar uchun).

### 1.4 Tungi rejim (magnitola)
Sozlama "Tunda xiralashtirish": 20:00–06:00 yoki yorug'lik sensori bo'yicha. `text.primary` → `#C5CAD0`, raqamlar ham. Holat ranglari o'zgarmaydi. Tungi rejimda §1.3 dagi 15:1 talabi qo'llanmaydi (ataylab xiralashtiriladi, `#C5CAD0` / `bg.base` = 11.9:1); minimal talab 7:1 (WCAG AAA).

## 2. Tipografiya

**Shrift:** Inter (SIL OFL), `res/font` ga joylanadi (`inter_regular`, `inter_medium`, `inter_semibold`). Raqamlar uchun **tabular figures** (`fontFeatureSettings = "tnum"`) — raqam o'zgarganda kenglik sakramasligi uchun. Boshqa shrift ishlatilmaydi.

### 2.1 Shkala
| Token | Telefon (sp) | Magnitola (sp) | Og'irlik | Qator balandligi | Harf oralig'i | Ishlatilishi |
|---|---|---|---|---|---|---|
| `num.hero` | 96 | 132 | SemiBold 600 | 1.0 | −0.03 em | Joriy tezlik |
| `num.large` | 56 | 72 | SemiBold 600 | 1.0 | −0.02 em | Kameragacha masofa |
| `num.medium` | 32 | 40 | Medium 500 | 1.1 | −0.01 em | Belgidagi chegara, o'rtacha tezlik |
| `num.small` | 20 | 24 | Medium 500 | 1.2 | 0 | Ro'yxatdagi masofalar |
| `title` | 20 | 24 | SemiBold 600 | 1.25 | −0.01 em | Ekran sarlavhasi, kartochka turi |
| `body` | 16 | 18 | Regular 400 | 1.45 | 0 | Asosiy matn |
| `body.strong` | 16 | 18 | Medium 500 | 1.45 | 0 | Ro'yxat elementi nomi |
| `label` | 14 | 16 | Medium 500 | 1.3 | +0.01 em | Tugma matni, birliklar |
| `caption` | 12 | 14 | Regular 400 | 1.3 | +0.02 em | Status qatori, izoh |
| `overline` | 11 | 12 | Medium 500 | 1.2 | +0.08 em, UPPERCASE | Bo'lim nomi (sozlamalarda) |

- Birliklar (`km/soat`, `m`) raqamdan keyin `label` uslubida, `text.secondary` rangda, raqamning tayanch chizig'ida (baseline).
- Matn **hech qachon** markazlashtirilgan paragraf bo'lmaydi (faqat raqamlar va qisqa yorliqlar).
- Sarlavhalar: faqat birinchi harf katta ("Ovoz sozlamalari", "Ovoz Sozlamalari" emas).

### 2.2 Qurilma klassi
`WindowSizeClass` + qurilma turi:
- **Magnitola** = landscape va `smallestWidthDp ≤ 600` va (`uiMode` car yoki `head_unit` sozlamasi yoqilgan yoki ekran nisbati ≥ 1.6). Foydalanuvchi sozlamada qo'lda tanlay oladi.
- Magnitola shkalasi ustunida qiymatlar.

## 3. Bo'shliq va to'r

**Asos — 4 dp.** Faqat shu qiymatlar: `space.1=4`, `space.2=8`, `space.3=12`, `space.4=16`, `space.5=20`, `space.6=24`, `space.8=32`, `space.10=40`, `space.12=48`, `space.16=64`.

| Kontekst | Telefon | Magnitola |
|---|---|---|
| Ekran chekka bo'shlig'i | 16 dp | 24 dp |
| Kartochka ichki bo'shlig'i | 16 dp | 20 dp |
| Elementlar orasidagi standart | 12 dp | 16 dp |
| Bo'limlar orasidagi | 24 dp | 32 dp |
| Ro'yxat qatori balandligi | 56 dp | 72 dp |

## 4. Shakl

| Token | Qiymat | Ishlatilishi |
|---|---|---|
| `radius.xs` | 4 dp | Badge, kichik teg |
| `radius.sm` | 8 dp | Tugma, input, ro'yxat bosilish yuzasi |
| `radius.md` | 12 dp | Kartochka, sheet yuqori burchaklari, overlay panel |
| `radius.full` | 50% | Faqat status nuqtasi va tezlik belgisi (aylana) |

Maksimal radius — 12 dp (aylanalardan tashqari). Chegara qalinligi: `stroke.hairline = 1 dp`, `stroke.focus = 2 dp`, `stroke.alert = 2 dp` (telefon) / `3 dp` (magnitola).

**Qatlamlar (elevation):** soya yo'q. Daraja `bg.base` → `bg.raised` → `bg.overlay` fon bilan ko'rsatiladi. Yorug' mavzuda faqat sheet va menyuga bitta soya: `0 4dp 16dp rgba(0,0,0,0.08)`.

## 5. Bosiladigan elementlar

| Token | Telefon | Magnitola |
|---|---|---|
| `touch.min` | 48 × 48 dp | 64 × 64 dp |
| `touch.primary` | 52 dp balandlik | 72 dp balandlik |
| `touch.gap` (qo'shni tugmalar orasi) | ≥ 8 dp | ≥ 16 dp |

Haydovchi ishlatadigan har qanday boshqaruv (Drive ekrani, overlay, tasdiqlash paneli) **har doim** magnitola o'lchamida, telefonda ham.

### 5.1 Tugmalar
| Variant | Fon | Matn | Chegara | Ishlatilishi |
|---|---|---|---|---|
| `Primary` | `fill.primary` | `text.inverse` | yo'q | Ekranda 1 ta asosiy amal |
| `Secondary` | `bg.raised` | `text.primary` | 1 dp `border.strong` | Qolgan amallar |
| `Ghost` | shaffof | `text.primary` | yo'q | Toolbar, kam muhim |
| `Danger` | `state.danger` | `#FFFFFF` | yo'q | Faqat qaytarib bo'lmaydigan amallar (o'chirish) |

- Balandlik: 44 dp (kichik, faqat sozlamalarda), 52 dp (standart), 72 dp (haydovchi).
- Gorizontal ichki bo'shliq: 16 / 20 / 24 dp.
- Ikonka + matn: ikonka 20 dp, oraliq 8 dp.
- Holatlar: `pressed` — fon `fill.pressed` yoki `bg.overlay`, 80 ms. `disabled` — 38% shaffoflik. Ripple **o'chirilgan**; o'rniga fon almashinuvi.
- Matn: `label`, jumla registrida ("Xabar berish"), hech qachon UPPERCASE emas.

### 5.2 Tanlash elementlari
- Switch: 52 × 32 dp, yo'lak `bg.inset` / yoqilganda `fill.primary`, dumaloq 24 dp. Material switch ishlatilmaydi.
- Segment (2–4 variant): 44/56 dp balandlik, fon `bg.inset`, tanlangan segment `bg.overlay` + 1 dp `border.strong`, radius 8.
- Slider (ovoz balandligi): yo'lak 4 dp, dastak 24 dp, magnitolada 32 dp.

## 6. Ikonkalar

- **Bitta to'plam:** [Lucide](https://lucide.dev) (ISC litsenziya), SVG → Compose `ImageVector` yo'l ma'lumotlari (`tools/icons/convert.sh` → `OgohIconData.kt`). VectorDrawable XML emas, chunki XML da chiziq qalinligi qotib qoladi, bizga esa telefon (1.75) va magnitola (2) uchun turli qalinlik kerak. Android resursi kerak bo'lgan joylar (bildirishnoma ikonkasi) alohida VectorDrawable bo'ladi. Faqat kerakli ikonkalar import qilinadi. Material Icons **ishlatilmaydi** (aralashib ketmasligi uchun).
- **To'r:** 24 × 24 dp, xavfsiz maydon 2 dp, chiziq qalinligi **1.75 dp** (telefon) / **2 dp** (magnitola), uchlari va burchaklari yumaloq.
- **O'lchamlar:** `icon.sm = 16`, `icon.md = 20`, `icon.lg = 24`, `icon.xl = 32` (kartochkadagi kamera turi), `icon.xxl = 48` (magnitola asosiy kartochka).
- Faqat chiziqli (outline). To'ldirilgan variant — faqat tanlangan holat (masalan, ovoz o'chirilgan).
- Rang: `text.primary` yoki `text.secondary`. Holat rangini faqat holatni bildirganda oladi.
- Ikonka hech qachon rangli doira/kvadrat ichiga joylanmaydi.

### 6.1 Kamera turlari — maxsus ikonkalar
Lucide'da yo'q. `tools/icons/custom/` da Lucide grammatikasida (24 grid, 1.75 chiziq, yumaloq uchlar) chiziladi:
| Tur | Ikonka nomi | Tavsif |
|---|---|---|
| `SPEED_FIXED` | `ic_cam_speed` | To'rtburchak kamera korpusi + obyektiv doirasi, ustunda |
| `AVG_START`/`AVG_END` | `ic_cam_average` | Ikki kamera, orasida punktir chiziq |
| `RED_LIGHT` | `ic_cam_redlight` | Svetofor (3 doira) + kichik kamera |
| `LANE` | `ic_cam_lane` | Kamera + pastda 2 ta parallel chiziq |
| `STOP_LINE` | `ic_cam_stopline` | Kamera + pastda gorizontal qalin chiziq |
| `MOBILE_RADAR` | `ic_radar_mobile` | Uchoyoq (tripod) ustida kamera |
| `POLICE_POST` | `ic_police_post` | Qalqon konturi |
| `DUMMY` | `ic_cam_dummy` | Kamera korpusi, ustidan diagonal chiziq |
| `LASER` | `ic_laser` | Nuqtadan chiquvchi 3 ta to'g'ri chiziq (nur) |

### 6.2 UI ikonkalar (Lucide nomlari)
| Joy | Ikonka |
|---|---|
| Xarita | `map` |
| Xabar berish | `plus` (matn bilan: "Xabar berish") |
| Ovozni o'chirish / yoqish | `volume-x` / `volume-2` |
| Sozlamalar | `settings-2` |
| GPS holati | `satellite` |
| Laser modul | `bluetooth` (ulangan: `bluetooth-connected`) |
| Sync | `refresh-cw` |
| Ortga | `chevron-left` |
| Keyingi | `chevron-right` |
| Yopish | `x` |
| Ha / Yo'q | `check` / `x` (matn bilan) |
| Ma'lumot | `info` |

## 7. Tezlik chegarasi belgisi (`SpeedLimitSign`)
Haqiqiy yo'l belgisi (3.24) shakli — haydovchi uni darhol taniydi:
- Aylana. Diametr: 48 dp (ro'yxat), 72 dp (telefon kartochka), 104 dp (magnitola kartochka).
- Halqa: `sign.ring`, qalinligi diametrning 11%.
- Yuza: `sign.face`. Raqam: `sign.text`, `num.medium` (diametrga moslab: 0.42 × D sp), SemiBold, tabular.
- Noma'lum chegara: halqa `border.strong`, yuza `bg.raised`, ichida "–" `text.secondary`.
- Tungi rejimda yuza `#E6E6E6` (ko'zni qamashtirmaslik uchun).

## 8. Harakat (motion)

| Token | Davomiylik | Egri chiziq | Ishlatilishi |
|---|---|---|---|
| `motion.fast` | 120 ms | `cubic-bezier(0.2, 0, 0, 1)` | Bosilish, kichik holat |
| `motion.base` | 200 ms | `cubic-bezier(0.2, 0, 0, 1)` | Kartochka paydo bo'lishi, sheet |
| `motion.exit` | 150 ms | `cubic-bezier(0.3, 0, 1, 1)` | Yo'qolish |
| `motion.pulse` | 1000 ms tsikl | sinus | OVER holatida yuqori chiziq (shaffoflik 1.0 ↔ 0.45) |

- Paydo bo'lish: shaffoflik 0→1 + 8 dp siljish. Kattalashish (scale) ishlatilmaydi.
- Raqam o'zgarishi: animatsiyasiz (tabular raqamlar sakramaydi). "Odometr" effektlari taqiqlangan.
- Prujina (spring/bounce) yo'q.
- Tizim "Animatsiyalarni kamaytirish" yoqilgan bo'lsa → barcha davomiyliklar 0, pulsatsiya o'rniga doimiy chiziq.
- 3 Hz dan tez miltillash taqiqlangan.

## 9. Komponentlar ro'yxati (`:core:designsystem`)
`OgohTheme`, `OgohButton`, `OgohIconButton`, `OgohSwitch`, `OgohSegmented`, `OgohSlider`, `OgohListItem`, `OgohSectionHeader`, `OgohCard`, `OgohSheet`, `OgohToast`, `OgohDivider`, `StatusDot`, `SpeedLimitSign`, `SpeedReadout`, `DistanceReadout`, `CameraTypeIcon`, `AlertCard`, `AlertBar`, `UpcomingList`, `AverageSpeedPanel`, `VerifyPrompt`, `StatusStrip`.

Har biri `ComponentGalleryScreen` (debug build) da barcha holatlari bilan, ikkala mavzuda, telefon va magnitola o'lchamida ko'rsatiladi. Compose `@Preview` lar: `phone-portrait 411×891`, `head-unit 1024×600`, `head-unit-wide 1280×720`.
