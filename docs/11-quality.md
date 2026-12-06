# 11 — Sifat: sinov, simulyatsiya, metrikalar

"Xato qilmaydigan" — bu va'da emas, o'lchanadigan maqsad. Quyidagi metrikalar har relizda tekshiriladi.

## 1. Test qatlamlari
| Qatlam | Nima | Qayerda |
|---|---|---|
| Unit | `:engine:*`, `:core:location` filtrlari, PhraseComposer, BLE dekoder | JVM, CI |
| Simulyatsiya | GPX marshrut + test bazasi → kutilgan ogohlantirishlar ketma-ketligi | JVM, CI (`:engine:alert` testlari) |
| Skrinshot | Barcha komponent va ekranlar, 3 o'lcham, 2 mavzu | CI (Roborazzi/Paparazzi) |
| Backend | Endpointlar, ishonch modeli, klasterlash | PHPUnit, CI (MySQL service container) |
| Dala | Haqiqiy haydash | Qo'lda, hisobot `docs/field-tests/` |

## 2. Simulyatsiya stsenariylari (`tools/routes/`)
Har stsenariy: `name.gpx` + `name.cameras.json` + `name.expected.json` (kutilgan voqealar: kamera id, bosqich, taxminiy vaqt ±2 s).

| # | Stsenariy | Kutilgan natija |
|---|---|---|
| S1 | To'g'ri yo'l, 1 kamera, 70 km/soat | APPROACH ~25 s oldin, NEAR, PASSED |
| S2 | Xuddi shu, qarama-qarshi yo'nalish | Ogohlantirish **yo'q** |
| S3 | Parallel yo'l 50 m narida kamera | **Yo'q** |
| S4 | Kamera oldidan 100 m da o'ngga burilish | APPROACH → 3 fiksatsiyada bekor, ovozsiz |
| S5 | GPS sakrashlari (200 m) har 20 s | Soxta ogohlantirish **yo'q** |
| S6 | Tunnel 8 s, kamera tunneldan 50 m keyin | Ogohlantirish uzilmaydi |
| S7 | O'rtacha tezlik uchastkasi 5 km, chegara 70, o'rtacha 75 | OVER_AVG, "Ruxsat" to'g'ri hisoblangan |
| S8 | 2 kamera 60 m oraliqda | Bitta guruh ogohlantirishi |
| S9 | Svetofor oldida 3 daqiqa turish | Yangi ogohlantirish yo'q, mavjud muzlatilgan |
| S10 | 120 km/soat magistral | APPROACH ≥ 800 m dan |
| S11 | Kamera aylana yo'l ichida | Faqat kirish yo'nalishida |
| S12 | U-burilish va qaytish | Qayta ogohlantirish beriladi |

Debug ilovada xuddi shu GPX lar "Simulyatsiya" menyusidan o'ynatiladi (soxta `LocationEngine` manbasi) — telefonda stolda turib tekshirish uchun.

## 3. Magnitola mosligi
`docs/head-units.md` jadvali (dala sinovlarida to'ldiriladi): model / protsessor / Android / zichlik / ekran / avto-start ishladimi / overlay / audio fokus / GPS sifati / izohlar.

Avto-start uchun tinglanadigan intentlar (vendor'ga qarab, hammasi `BootReceiver` da, xavfsiz tekshiruv bilan):
`android.intent.action.BOOT_COMPLETED`, `android.intent.action.QUICKBOOT_POWERON`, `com.htc.intent.action.QUICKBOOT_POWERON`, `android.intent.action.ACTION_MY_PACKAGE_REPLACED`. Vendor ACC intentlari dala sinovlarida aniqlanib ro'yxatga qo'shiladi.

## 4. Reliz metrikalari (maqsadlar)
| Metrika | Maqsad | Qanday o'lchanadi |
|---|---|---|
| Soxta ogohlantirish | < 1 / 100 km | Dala sinovi jurnali + "Yo'q" ovozlari ulushi |
| O'tkazib yuborilgan ACTIVE kamera | < 1% | Dala sinovi: ma'lum kameralar ro'yxati bo'yicha |
| Ogohlantirish oldindan vaqti | ≥ 15 s (≤ 100 km/soat da) | Simulyatsiya + dala |
| Fiksatsiya → ekran kechikishi | ≤ 150 ms | Benchmark |
| Crash-free sessiyalar | ≥ 99.5% | ACRA |
| Batareya (telefon, ekran o'chiq) | ≤ 4% / soat | Android Battery Historian / qo'lda |
| Snapshot yuklash (3G) | ≤ 10 s | Dala |
| "Yo'q" ovozlari ulushi ACTIVE da | < 5% | Admin statistika |

## 5. Dala sinovi tartibi
1. Marshrut tanlanadi (shahar + magistral, ≥ 50 km), unda ma'lum kameralar oldindan admin panelda belgilanadi.
2. **Sozlamalar → Sinov jurnali** yoqiladi (barcha buildlarda bor, standart o'chiq: magnitolalarda imzolangan release turadi). Har haydash uchun `files/fieldlog/YYYYMMDD-HHMMSS.csv` yoziladi: GPS treki (sekundiga 1 nuqta), har ogohlantirish hodisasi va "Ha"/"Yo'q" javoblari. Fayllar faqat qurilmada, serverga yuborilmaydi; oxirgi 30 tasi saqlanadi. Simulyatsiya yozilmaydi.
3. Haydashdan keyin **"Jurnalni ulashish"** (Android ulashish oynasi) orqali Telegram'ga yuboriladi va `docs/field-tests/YYYY-MM-DD-marshrut.md` hisobotiga aylantiriladi (Claude Code tahlil qiladi; format `docs/field-tests/README.md` da).
4. Har topilgan xato → simulyatsiya stsenariysi (S13, S14, …) sifatida qo'shiladi, shunda qaytmaydi.

### 5.1 Fon xizmati tekshiruvi (Bosqich 2 dan)
Emulyatorda yoki CI da tekshirib bo'lmaydi; birinchi haqiqiy magnitola/telefonda bajariladi, natija `docs/head-units.md` ga yoziladi.
1. Onboarding'dagi barcha ruxsatlar berilgan, "Davom etish" bosilgan.
2. **Avto-start:** magnitola o'chirib yoqiladi → 1 daqiqa ichida "OGOH faol · …" bildirishnomasi chiqadi (ilovani ochmasdan).
3. **Ekran o'chiq GPS:** haydash vaqtida ekran 1 soat o'chiq; keyin ekran yoqilganda bildirishnomadagi tezlik joriy, holat "GPS signali yo'q" emas. Debug `adb logcat -s Timber` bo'lsa, "Drive service" xabarlari ko'rib chiqiladi.
4. **Tunnel:** tunneldan o'tishda status 10 s gacha sariq (PREDICTED), keyin qizil (LOST); chiqishda yashilga qaytadi.
5. Bildirishnomadagi "To'xtatish" xizmatni to'xtatadi; ilova qayta ochilganda xizmat yana ishga tushadi.
