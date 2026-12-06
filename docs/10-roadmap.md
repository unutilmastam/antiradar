# 10 — Bosqichma-bosqich reja

Claude Code'ga buyruq: **"docs/10-roadmap.md dagi N-bosqichni bajar"**. Har bosqich alohida branch (`phase/N-nomi`) → PR → CI yashil → `main` ga merge.

**Hosting qarori (2026-12-05, egasi):** hamma bosqichlar avval GitHub'da yoziladi va GitHub Actions'da yig'iladi/sinovdan o'tadi. Hostmaster'ga ko'chirish ilova to'liq tayyor bo'lgach, 11-bosqichda bir martada qilinadi. Shu sababli bosqichlardagi server bilan bog'liq qabul mezonlari (domendagi endpointlar, cPanel cron) GitHub Actions'dagi MySQL service konteyneri va lokal `php -S` serveri ustida tekshiriladi; haqiqiy domendagi tekshiruv 11-bosqichga o'tkaziladi.

Har bosqichda: "O'qish" — boshlashdan oldin o'qiladigan hujjatlar; "Natija" — nima qilinadi; "Qabul" — tugadi deyish mezonlari.

---

## Bajarilish tartibi
Bosqich raqamlari o'zgarmaydi, lekin **10 (Xarita) 4-bosqichdan keyin** bajariladi: haydash ekrani bilan birga ilova boshidanoq to'liq antiradar ko'rinishida bo'lishi uchun (egasining talabi). Tartib: 0 → 1 → 2 → 3 → 4 → 10 → 5 → 6 → 7 → 8 → 9 → 11. 10-bosqichda admin panel xaritasi yo'q (u 8-bosqichda).

## Bosqich 0 — Poydevor
**O'qish:** CLAUDE.md, 01.
**Natija:**
- `android/` Gradle loyiha: barcha modullar (01, §2.2) bo'sh holda, version catalog (`gradle/libs.versions.toml`), Hilt, ktlint, detekt.
- `backend/` Slim 4 skeleti, `GET /v1/health`, `.env.example`, migratsiya runner, PHPUnit.
- `firmware/laser-module/` PlatformIO skeleti (ESP32-C3, LED miltillaydi).
- GitHub Actions:
  - `android.yml`: lint + unit test + `assembleRelease` (imzolash `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` sirlari bilan; sirlar bo'lmasa debug APK) → artifact `ogoh-apk`.
  - `backend.yml`: PHP 8.2, composer, PHPUnit, PHPStan level 6.
  - `firmware.yml`: `pio run` → artifact `.bin`.
- Imzolash kaliti: Claude Code keystore'ni o'z muhitida (`keytool`) yaratadi. Claude Code muhitidan repo sirlarini yozish (Actions secrets API) proxy tomonidan taqiqlangan, shuning uchun 4 ta qiymat egasiga beriladi va u ularni GitHub veb-sahifasida (Settings → Secrets and variables → Actions) telefondan qo'yadi — qadamlar `docs/SETUP.md` da. Keystore **hech qachon** commit yoki Actions artifact bo'lmaydi (repo ochiq). Zaxira nusxa (base64) egasiga beriladi — u xavfsiz joyda saqlaydi; yo'qolsa ilovani yangilab bo'lmaydi.
- `docs/SETUP.md`: sirlar ro'yxati, hostingga birinchi deploy, cPanel cron qo'shish — telefondan bajariladigan qadamlar bilan.
- Xarita tayl manbasini tanlash (OpenFreeMap / MapTiler) va qarorni 01-hujjatga yozish.

**Qabul:** 3 ta workflow yashil; APK telefonga o'rnatiladi va bo'sh ekran ochiladi; CI ichida `GET /v1/health` → `{"ok":true}` (domendagi tekshiruv — 11-bosqichda).

## Bosqich 1 — Dizayn tizimi
**O'qish:** 06, 07.
**Natija:** `:core:designsystem` to'liq: tokenlar (ranglar ikkala mavzu, tipografiya ikkala shkala, bo'shliq, radius, motion), Inter shrifti, Lucide + maxsus kamera ikonkalari (VectorDrawable), 06 §9 dagi barcha komponentlar. Debug `ComponentGalleryScreen`.
**Qabul:** Galereya barcha komponentlarni barcha holatlarda ko'rsatadi; skrinshot testlari (Paparazzi yoki Roborazzi) telefon va magnitola o'lchamida; kodda designsystem'dan tashqarida `Color(0x` va raqamli `.dp` yo'q (detekt qoidasi).

## Bosqich 2 — Joylashuv va fon xizmati
**O'qish:** 03 §1, 01 §2.5–2.6, 07 §10–11.
**Natija:** `:core:location` (filtr, Kalman, dead reckoning), `DriveService`, `BootReceiver`, onboarding ekranlari, foreground bildirishnoma.
**Qabul:** Magnitola qayta yonganda xizmat o'zi ishga tushadi; ekran o'chiq holda 1 soat GPS uzilmaydi; `LocationEngine` uchun unit testlar (sakrash, eski fiksatsiya, tunnel).

## Bosqich 3 — Baza: server + sync
**O'qish:** 02 §1–3, 04, 05.
**Natija:** Migratsiyalar, qurilma ro'yxatdan o'tishi + HMAC, `osm-import` cron, `score`, `snapshot-build`, snapshot/delta endpointlari. Ilovada Room, `CameraRepository`, `CameraIndex`.
**Qabul:** OSM importidan keyin bazada O'zbekiston nuqtalari bor; ilova birinchi ochilishda snapshot oladi, keyin faqat delta; offline rejimda indeks Room'dan tiklanadi; HMAC noto'g'ri bo'lsa 401.

## Bosqich 4 — Ogohlantirish dvigateli + Drive ekrani + ovoz
**O'qish:** 03 (to'liq), 07 §1–2, 09.
**Natija:** `:engine:alert` (indeks so'rovi, mos kelish, histerezis, bosqichlar, o'rtacha tezlik), `:core:audio`, Drive ekrani barcha holatlar bilan. Debug "Simulyatsiya" rejimi: `tools/routes/*.gpx` ni 1×/4× tezlikda o'ynatish (11-hujjat).
**Qabul:** 11-hujjat §2 dagi barcha simulyatsiya stsenariylari o'tadi; `onFix` ≤ 2 ms (benchmark testi); ekran 07-hujjatdagi o'lchamlarga mos (skrinshot testlari).

## Bosqich 5 — Overlay
**O'qish:** 07 §4, §6.
**Natija:** `OverlayController` (WindowManager + ComposeView), yig'ilgan/ogohlantirish/o'rtacha tezlik holatlari, sudrash, chetga yopishish, VerifyPrompt overlay varianti.
**Qabul:** Yandex Navigator ustida ishlaydi; pozitsiya saqlanadi; ilova oldinda bo'lsa yashirinadi.

## Bosqich 6 — Xabar berish, ovozlar, jonli qatlam
**O'qish:** 02 §4, §7, 04 §3.4–3.6, 07 §5–6.
**Natija:** Report sheet, `outbox` + WorkManager, `/v1/reports`, `/v1/votes`, `/v1/live`, `live-expire`, trust modeli, VerifyPrompt.
**Qabul:** Bir qurilmadan xabar → ikkinchi qurilmada ≤ 90 s ichida jonli ogohlantirish; offline xabar internet kelganda yuboriladi; rate limit ishlaydi; 3 ta "Ha" → CANDIDATE ACTIVE ga o'tadi (integratsion test).

## Bosqich 7 — Passiv aniqlash
**O'qish:** 02 §5, §6.
**Natija:** `:engine:brake` (BrakeDetector + o'tish hisoblari), telemetriya endpointlari, `cluster` cron, admin uchun nomzodlar qatlami (oddiy JSON hozircha).
**Qabul:** BrakeDetector unit testlari (svetofor, burilish, tirbandlik rad etiladi; kamera oldidagi sekinlashish qabul qilinadi); sintetik ma'lumot generatori (`backend/tools/synth-brakes.php`) bilan klaster kutilgan nomzodni topadi va soxta nomzod bermaydi.

## Bosqich 7b — Mamlakat bazalari
**O'qish:** 02 §3, 04 §3.2a, 05, 07 §8.
**Natija:** Har kameraning `country` maydoni, OSM importi hududlar bo'yicha (UZ, RU subyekt guruhlari, KZ, KG, TJ), mamlakat snapshot/delta, `GET /v1/regions`; ilovada "Kamera bazalari" ekrani: yuklash, yangilash, o'chirish.
**Qabul:** Ilova bir nechta paketni saqlaydi va internetsiz hammasidan ogohlantiradi; paket o'chirilsa faqat uning kameralari o'chadi; eski (v2) ilova bazasi UZ paketi sifatida saqlanib qoladi; CI'da Overpass'dan UZ importi o'tadi.

## Bosqich 8 — Admin panel
**O'qish:** 04 §5, 06.
**Natija:** Login + TOTP, xarita, obyekt tafsilotlari, amallar, navbat, qurilmalar, statistika, audit log.
**Qabul:** iPad Safari'da barcha amallar ishlaydi; har amal `audit_log` ga yoziladi; `locked` obyekt cron tomonidan o'zgartirilmaydi.

## Bosqich 9 — Laser moduli
**O'qish:** 08, 03 §6.
**Natija:** Firmware (ushlash, avto-porog, klassifikator, BLE GATT, o'rganish rejimi, BLE OTA), `:hw:laser`, Modul ekrani.
**Qabul:** Stol sinovi (08 §5.1) o'tadi; ilova modulni avtomatik qayta ulaydi; LASER voqeasi ≤ 200 ms da ekranda; firmware telefondan OTA bilan yangilanadi.

## Bosqich 10 — Xarita
**O'qish:** 07 §7.
**Natija:** `:feature:map`, uslub JSON lari, markerlar, klasterlash, marker sheet.
**Qabul:** 10 000 marker bilan 60 fps ga yaqin (o'rta telefon), magnitolada ≥ 30 fps; atributsiya ko'rinadi.

## Bosqich 11 — Mustahkamlash va chiqarish
**O'qish:** 11.
**Natija:** Hostmaster'ga birinchi deploy (`docs/SETUP.md` §3–4, cron), domendagi barcha endpointlarni tekshirish, ilova o'zini yangilashi (`/v1/app/latest`), ACRA crash hisobotlari, batareya profillash, magnitola moslik ro'yxati, Play Store listing matnlari (uz/ru), maxfiylik siyosati sahifasi.
**Qabul:** 11-hujjat §4 metrikalari bajarilgan; 3 xil magnitolada 1 haftalik real sinov hisoboti `docs/field-tests/` da.

---

## Keyingi versiyalar (hozir qilinmaydi)
- Pullik "Pro" (masalan: laser modul integratsiyasi, offline xarita, kengaytirilgan sozlamalar).
- Rul tugmalari orqali xabar berish.
- Ko'prik/estakada qatlamlari (`layer`).
- Kirill o'zbek va ingliz tillari.
- iOS (CarPlay) — alohida loyiha.
