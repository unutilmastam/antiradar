# 09 — Ovozli ogohlantirishlar

Magnitolalarning aksariyatida o'zbekcha TTS yo'q. Shuning uchun ovoz **oldindan yozilgan** bo'laklardan yig'iladi (`:core:audio`, `PhraseComposer`).

## 1. Yozuv talablari
- Diktor: 1 erkak + 1 ayol (sozlamada tanlanadi). Sokin, aniq, neytral ohang — reklama yoki radio boshlovchisi ohangi emas.
- Format: Opus/OGG, mono, 48 kHz, −16 LUFS, boshida va oxirida 30 ms jimlik, ortiqcha nafas olib tashlangan.
- Fayl nomi: `res/raw/v_{voice}_{key}.ogg`, masalan `v_m_cam_speed.ogg`. Bir to'plam 50 fayl, ≈ 350 KB.
- Ovozni loyiha egasi o'zi studiyada yozishi mumkin, yoki professional diktor.
- Birinchi to'plam (erkak, `v_m_*`) ElevenLabs bilan yasalgan; `tools/voice/` ichidagi skript bitta yozuvni jimliklar bo'yicha kesadi.

### 1.1 Yozuvlar tayyor bo'lgunicha
Ilova yozuvsiz ham ishlaydi, har bir ibora uchun tartib:
1. `res/raw/v_{voice}_{key}.ogg` bor bo'lsa — yozuv (asosiy yo'l).
2. Yo'q bo'lsa va qurilmada ilova tili (uz/ru) uchun tizim TTS bo'lsa — o'sha bo'laklarning matni (`strings.xml`, `voice_*`) TTS bilan, bir ibora sifatida aytiladi.
3. Hech biri bo'lmasa — faqat signal: `APPROACH` uchun `tone_near` ikki marta (oraliq 120 ms). O'zbek tilida boshqa tilga (rus) o'tilmaydi — haydovchi ekranda ko'radi.

Yozuvlar o'zbekcha: ilova tili rus bo'lsa ular ishlatilmaydi (2-qadamdan boshlanadi), rus yozuvlari keyinroq. Ayol ovozi tanlangan, lekin `v_f_*` hali yo'q bo'lsa — erkak yozuvi.

Sabab: yozuv sessiyasi 11-bosqichgacha bo'lmasligi mumkin, lekin 4-bosqichdan boshlab ilova telefonda sinovdan o'tkaziladi.

## 2. Iboralar
| Kalit | Matn |
|---|---|
| `cam_speed` | Tezlik kamerasi |
| `cam_dummy` | Soxta kamera |
| `cam_average_start` | O'rtacha tezlik uchastkasi boshlanadi |
| `cam_average_end` | Uchastka tugadi |
| `cam_redlight` | Svetofor kamerasi |
| `cam_lane` | Yo'lak kamerasi |
| `cam_stopline` | To'xtash chizig'i kamerasi |
| `radar_mobile` | Ko'chma radar |
| `police_post` | Yo'l patrul posti |
| `two_cameras` | Ikki kamera |
| `three_cameras` | Uch kamera |
| `limit` | Cheklov |
| `laser` | Lazer. Tezlikni kamaytiring |
| `gps_lost` | GPS signali yo'qoldi |
| `gps_back` | GPS tiklandi |
| `module_lost` | Lazer modul uzildi |
| `module_back` | Lazer modul ulandi |
| `over_avg` | O'rtacha tezlik oshib ketdi |
| `ahead` | Oldinda |
| `n_10` … `n_150` | o'n, yigirma, o'ttiz, qirq, ellik, oltmish, yetmish, sakson, to'qson, yuz, yuz o'n, yuz yigirma, yuz o'ttiz, yuz qirq, yuz ellik |
| `n_100m` … `n_900m` | yuz metr, ikki yuz metr, … to'qqiz yuz metr |
| `n_1km` | bir kilometr |
| `n_1_5km` | bir yarim kilometr |
| `slow_down` | Tezlikni kamaytiring |
| `report_sent` | Xabar yuborildi |
| `thanks` | Rahmat |
| `verify_ask` | Kamera joyidami? |
| `sound_on` | Ovoz yoqildi |

## 3. Yig'ish qoidalari
- APPROACH: `[tur]` + (chegara ma'lum bo'lsa) `[limit] [n_XX]`. Misol: "Tezlik kamerasi. Cheklov yetmish."
- Masofa standart bo'yicha **aytilmaydi** (ekranda bor, ovoz qisqa bo'lishi kerak). Sozlamada "Masofani aytish" yoqilsa: `[ahead] [n_400m]`, 100 m ga yaxlitlab.
- Ikki kamera < 80 m: `[two_cameras]` + birinchisining chegarasi; uch va undan ko'p: `[three_cameras]`.
- `DUMMY` turi `[cam_dummy]` bilan aytiladi (haydovchi soxta kamerani haqiqiysidan ajratishi uchun).
- Masofa 1250 m va undan ko'p bo'lsa: `[n_1_5km]` (AVG_START va POLICE_POST oldindan aytiladi).
- Bo'laklar orasida 120 ms pauza.
- Navbat: yangi ibora boshlanganda eskisi to'xtatiladi faqat yuqoriroq ustuvorlikda (`LASER` > `OVER` > `APPROACH` > xizmat xabarlari).

## 4. Signallar (tonlar)
Sintez qilinadi (`AudioTrack`, fayl emas), shuning uchun har qanday qurilmada bir xil:
| Signal | Parametrlar |
|---|---|
| `tone_near` | 880 Hz, 120 ms, 1 marta |
| `tone_over` | 1320 Hz, 90 ms × 2, oraliq 70 ms |
| `tone_laser` | 1760 Hz ↔ 1320 Hz almashinuvi, har 150 ms, signal davomida |
| `tone_passed` | 660 Hz → 990 Hz, 2 × 80 ms, balandlik −6 dB |
Hammasi 5 ms fade-in/out bilan (chertish ovozi chiqmasligi uchun).

## 5. Audio fokus
- `AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE`, `CONTENT_TYPE_SPEECH`.
- `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` — musiqa pasayadi, to'xtamaydi.
- Ba'zi magnitolalar fokusni noto'g'ri boshqaradi → sozlamada "Audio oqim": `Navigatsiya / Musiqa / Signal` (standart: Navigatsiya).
