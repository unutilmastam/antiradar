# Changelog

## Bosqich 11 — Mustahkamlash va chiqarish (2026-12-06, dala sinovlari kutilmoqda)
- Deploy: `backend` ishi `main` ga push'da yoki *Run workflow* da FTPS orqali `ogoh.itcode.uz` ga yuklaydi; birinchi deployda `.env` (yangi `APP_KEY`) va bir martalik admin kodi faqat serverda yaratiladi, migratsiyalarni cron qo'llaydi. Birinchi admin — `/admin/setup`.
- Ilova o'zini yangilaydi: `android` ishi imzolangan APK ni `downloads/` ga va `latest.json` ni yuklaydi, ilova `GET /v1/app/latest` orqali ko'radi, SHA-256 ni tekshirib o'rnatadi. Versiya `1.0.<CI raqami>`.
- ACRA crash hisobotlari (`POST /v1/crash`, shaxsiy ma'lumotsiz), admin panelda "Xatolar". Maxfiylik sahifasi `/privacy` (uz/ru), eski ma'lumotlarni tozalash `cleanup` vazifasi.
- "Sinov jurnali": GPS treki, ogohlantirishlar va ovozlar CSV ga faqat qurilmada yoziladi, Sozlamalardan Telegram'ga ulashiladi (`docs/field-tests/README.md`).
- Hujjatlar: Play listing (uz/ru), magnitolalar ro'yxati, batareya o'lchash tartibi.
- Cheklovlar: 3 magnitolada 1 haftalik sinov, batareya va §4 metrikalari egasi tomonidan o'tkaziladi; Play'ga chiqish uchun o'z-o'zini yangilashsiz `play` flavor kerak.

## Bosqich 9 — Laser modul (2026-12-06)
- Firmware (ESP32-C3, `ogoh-laser.bin` CI artifakti): impuls yig'ish, klassifikator (8+ impuls, PRF 100 Hz–5 kHz, CV ≤ 0.15, lampa miltillashi va IR pult rad etiladi), avto-porog, NimBLE GATT, BLE orqali OTA (SHA-256 tekshiruvi). Sintetik simulyatsiya: 1 soat shovqin → 0 soxta LASER, birinchi hodisa ≤ 200 ms.
- Android `hw:laser`: protokol kodeki, GATT navbati, avtomatik qayta ulanish, OTA. Lazer ogohlantirishi darhol: qizil chiziq, "Lazer" kartochkasi, uzluksiz ton, 6 s va har paketda uzayadi.
- Haqiqiy lazer hodisasi `MOBILE_RADAR` (`source=laser`) sifatida xabar qilinadi: GPS ≤ 30 m, 300 m / 5 daqiqada bir marta, TEST va simulyatsiyadan emas. "Lazer modul uzildi/ulandi" ovozi.
- "Laser modul" ekrani: qidirish, juftlash, sezgirlik, kuchlanish, "Sinov signali", fayldan firmware yangilash, "Modulni unutish"; versiyaga 7 marta bosilsa o'rganish rejimi.
- Backend: `POST /v1/telemetry/laser-raw` faqat lab qurilmalardan (admin panelda belgilanadi), yozuvlar outbox orqali 50 tadan.
- Cheklovlar: stend, real shovqin va yo'l sinovlari apparat bilan hali o'tkazilmagan; overlay'da lazer alohida ko'rsatilmaydi.

## Bosqich 8 — Admin panel (2026-12-06)
- `/admin`: login + parol + 2FA (TOTP, RFC 6238 vektorlari bilan tekshirilgan), IP bo'yicha 15 daqiqada 10 urinish, sessiya 12 soat (cookie `HttpOnly`/`Secure`/`SameSite=Strict`, bazada faqat xesh), har formada CSRF, qat'iy CSP.
- Xarita (Leaflet, OSM): Faol/Eskirgan/Nomzod/Jonli qatlamlari; kamera sahifasi: ma'lumotlar, ishonch grafigi, ovozlar, xabarlar, signallar tarixi.
- Amallar: tasdiqlash, rad etish, tur/chegara/yo'nalish (xaritani bosib), qulflash, yaqin nuqtani birlashtirish; har biri `audit_log` ga yoziladi va `version` oshadi, ilovalarga delta bilan boradi.
- Qulflangan obyektni `score`, `cluster` va OSM importi o'zgartirmaydi (testlar bilan). "Ko'rib chiqish" navbati, qurilmalarni bloklash, statistika (mamlakat bo'yicha, cron holati), audit.
- Admin faqat serverda yaratiladi: `php bin/admin.php create <login>` (SETUP §3). Cheklov: panel hozircha faqat o'zbekcha.

## Bosqich 7b — Mamlakat bazalari (2026-12-06)
- Server: har kameraning `country` maydoni; snapshot/delta `?country=`, `GET /v1/regions` (kameralar soni, hajm, bbox). Standart paketlar: UZ, RU, KZ, KG, TJ (`COUNTRIES`).
- OSM importi tunda har 10 daqiqada bitta hudud: mamlakat yoki Rossiyaning 10 ta subyekt guruhi (butun Rossiya so'rovi 45 s ga sig'madi). CI'da: UZ 537 ta, Moskva 1041 ta obyekt, 16 s.
- Ilova: Room v3 (eski baza UZ paketi bo'lib qoladi), har paket alohida sync; "Sozlamalar" ochiladi: "Kamera bazalari" (yuklash, yangilash, o'chirish, "Siz shu yerdasiz"), telemetriya va tasdiqlash so'rovlari.
- Yuklangan paketlar telefonda saqlanadi, internetsiz ogohlantiradi; internet yo'qda tanlangan paket navbatda turadi va keyin o'zi yuklanadi.
- Cheklovlar: svetoforlar (`osm-signals`) hozircha faqat UZ; chegaradagi yangi nomzodning mamlakati yaqin kamera yoki taxminiy bbox bo'yicha.

## Bosqich 7 — Passiv ma'lumot (2026-12-06)
- Android: `BrakeDetector` (02 §5.1: ≥45 km/soat dan ≥15 % va ≥10 km/soat sekinlash, ≤400 m, ≥20 km/soat, 600 m da tiklanish, burilishsiz, aniq GPS, ma'lum kamera yonida emas) va `PassCounter` (har 50 m, geohash7 + yo'nalish).
- Telemetriya outbox orqali: tormozlar 200 tadan paket, soat yaxlitlanadi; sozlamada o'chirilsa hech narsa yozilmaydi.
- Backend: `POST /v1/telemetry/brake|passes` (`client_id` bilan idempotent, soatiga 10 ta), haftalik `osm-signals`, har 10 daqiqada `cluster` (DBSCAN 35 m, ±30°).
- Nomzod qoidalari: ≥8 qurilma, ≥3 kun, radius ≤45 m, ulush ≥0.35; svetofor yonida → RED_LIGHT; natija CANDIDATE (bayroq 8, ishonch ≤0.45) va `candidates.geojson`.
- Sintetik test (`tools/synth-brakes.php`): 23 klaster ichidan aynan 1 nomzod — kamera, SPEED_FIXED, 60 km/soat, 12 qurilma.
- Cheklovlar: sintetik o'tishlar tool bilan o'chirilmaydi; `cleanup` job hali yo'q.

## Bosqich 6 — Xabar berish, ovozlar, jonli qatlam (2026-12-06)
- Backend: `POST /v1/reports`, `POST /v1/votes`, `GET /v1/live`, `live-expire` (har daqiqa), ishonch modeli ("Ha" +0.40×trust), qurilma bo'yicha rate limit (429 + `Retry-After`); integratsion test: 3 ta "Ha" → CANDIDATE ACTIVE.
- Android: Room `outbox` + WorkManager (internet kelganda yuboradi, 7 kundan eskisi o'chadi), imzolangan POST va `/v1/live` klienti.
- Jonli qatlam: harakatda har 60 s (uzoq yurilganda 30 s) so'raladi, ko'chma radar va YPX posti ogohlantirish dvigateliga kamera kabi qo'shiladi.
- "Xabar berish" sheet'i (2×2, 8 s, "Boshqa kamera" faqat to'xtaganda), "Yuborildi · Bekor qilish" 5 s; xaritada "Bor"/"Yo'q" ishlaydi.
- "Bu yerda kamera bormidi?" (02 §7): o'tgandan 30–80 m keyin, ≤110 km/soat, safarga 3 ta, 3 daqiqa oraliq; overlay'da ham.
- Cheklovlar: jonli voqealar Room'da keshlanmaydi; ovozlar ko'pchiligiga qarab trust tuzatish va hotspot belgisi keyinga qoldi.

## Bosqich 5 — Overlay (2026-12-05)
- Navigator ustidagi panel: yig'ilgan (tezlik + GPS nuqtasi), ogohlantirish (tur, masofa, chegara belgisi, holat rangidagi chegara), o'rtacha tezlik ("O'rt. 68 / Ruxsat 74") va tasdiqlash varianti (320×120, 56 dp tugmalar); magnitola va telefon o'lchamlari, skrinshot testlarida.
- Sudrash, qo'yib yuborilganda yaqin vertikal chetga yopishish (12 dp, `motion.base`), pozitsiya har ekran yo'nalishi uchun alohida saqlanadi; panel kattalashganda o'z chetida qoladi.
- Bosish ilovani ochadi, 600 ms bosish shu safar uchun yashiradi ("Overlay yashirildi"); ilova ochiq bo'lsa, sozlama o'chiq yoki ruxsat yo'q bo'lsa ko'rinmaydi.
- Ovoz: ElevenLabs bilan yasalgan 50 ta erkak ovozi yozuvi (`tools/voice/split.py` bitta fayldan kesadi), yangi iboralar: soxta kamera, uch kamera, bir yarim kilometr; ayol ovozi rejadan olib tashlandi.
- Cheklov: Yandex Navigator ustida haqiqiy qurilmada sinov dala sinovlarida (CI'da emulyator yo'q); tasdiqlash paneli 6-bosqichda ulanadi.

## Bosqich 10 — Xarita (2026-12-05)
- `:feature:map`: MapLibre 13.0.2 (Kotlin 2.1 bilan mos oxirgi versiya), OpenFreeMap vektor tayllari; uslublar `tools/map/generate_styles.py` dan — monoxrom qorong'i va yorug', POI/relyefsiz, 15-zoomdan 3D binolar.
- "Kuzatish" rejimi: xarita yo'nalishga buriladi, 3D da 50° qiyalik; foydalanuvchi surganda to'xtaydi, "Markazlash" qaytaradi. Magnitolada +/− tugmalari.
- Kameralar: tur ikonkali markerlar, yo'nalish sektori, STALE punktir, jonli radar ko'k; 13-zoomdan pastda klaster (bosilsa yaqinlashadi). 10 000 kamera GeoJSON ga fonda, baza o'zgargandagina.
- Marker sheet: tur, chegara belgisi, ishonch (yuqori/o'rta/past), manba (OSM/haydovchilar). "Bor"/"Yo'q" faqat to'xtaganda ko'rinadi, yuborish 6-bosqichda.
- "3D xarita" sozlamasi (Avto: telefon va 64-bit magnitola), Drive ekranidagi "Xarita" tugmasi ishlaydi, orqaga tugmasi Drive ga qaytaradi.
- Cheklov: "Oxirgi tasdiq: N kun oldin" hali yo'q (mijoz bazasida sana saqlanmaydi); tayl manzili serverdan (`/v1/config`) 11-bosqichda.

## Bosqich 4 — Ogohlantirish dvigateli, Drive ekrani, ovoz (2026-12-05)
- `:engine:alert`: ko'rish masofasi L, 5 ta shart, 2/3 fiksatsiya histerezisi, APPROACH/NEAR/OVER/PASSED, 10 daqiqalik takror taqiqi (U-burilishda bekor), 80 m guruhlar, to'xtaganda va GPS yo'qolganda muzlatish (30 s), o'rtacha tezlik uchastkasi va "Ruxsat" formulasi. 10 000 kamera bilan bitta fiksatsiya ≈ 0.06 ms (JVM).
- 11 §2 dagi S1–S12 stsenariylari: `tools/routes/generate.py` GPX + kameralar + kutilgan voqealarni yozadi, test ularni haqiqiy GPS filtri orqali o'ynatadi (±2 s). S4 dvigateldagi xatoni topdi: burilgandan keyin orqada qolgan kamera "o'tildi" deb ovoz chiqarardi — tuzatildi (03 §3.3).
- `:core:audio`: iboralar (09 §3), sintez qilingan signallar (09 §4), ustuvorlik navbati, navigatsiya audio fokusi; yozuvlar yo'qligi uchun TTS yoki faqat signal (09 §1.1).
- Drive ekrani: magnitola va telefon tartiblari, barcha holatlar (kamera, NEAR, OVER, o'tildi, guruh, o'rtacha tezlik, bo'sh, GPS yo'q, baza yo'q) skrinshot testlarida; bildirishnoma "Oldinda: Tezlik kamerasi · 420 m".
- Debug ilovada "OGOH simulyatsiya": 12 ta marshrut 1×/4× tezlikda, o'z kameralari bilan, virtual soat orqali.
- Hujjat qarorlari: OSM nuqtalari 0.70 dan boshlanadi (darhol faol), xarita bosqichi 4-dan keyin, 3D xarita qurilmaga qarab avtomatik; L — ogohlantirish boshlanadigan masofa.

## Bosqich 3 — Baza: server + sync (2026-12-05)
- Server: to'liq sxema (05), qurilma ro'yxatdan o'tishi (sir APP_KEY bilan AES-256-GCM), HMAC imzo (so'rov qatori ham imzolanadi, `clock_skew`), `/v1/cameras/snapshot` (ETag, gzip fayl) va `/v1/cameras/delta`.
- Cron: `osm-import` (Overpass, 25 m/±45° birlashtirish, kunlik +0.02, yo'qolganga −0.10), `score` (holat o'tishlari), `snapshot-build`; qo'lda: `php bin/job.php <ish>`. CI'da jonli import: 537 ta O'zbekiston nuqtasi (500 tezlik, 37 svetofor).
- Ilova: Room kesh, imzolangan OkHttp mijoz (Keystore'dagi sir, server vaqtiga moslash, qayta ro'yxat), `CameraSync` (birinchi marta snapshot, keyin delta), `CameraIndex` (0.01° to'r), 6 soatlik WorkManager.
- Testlar: server 49 ta (MySQL integratsiya), Android: imzo vektorlari server bilan bir xil, MockWebServer, Room (Robolectric), sync va offline tiklash.
- Ochiq: OSM nuqtalari CANDIDATE (0.60) bo'lib tushadi va 02 §3 bo'yicha faqat tasdiq yoki 5 kunlik importdan keyin ACTIVE bo'ladi — shungacha snapshot bo'sh. O'rtacha tezlik uchastkasi uzunligi to'g'ri chiziq bo'yicha (admin 10-bosqichda tuzatadi).

## Bosqich 2 — Joylashuv va fon xizmati (2026-12-05)
- `:core:location`: faqat `GPS_PROVIDER` (GMS yo'q); `LocationEngine` eski/noaniq/sakragan fiksatsiyalarni tashlaydi, tezlikni Kalman bilan silliqlaydi, 8 km/soat dan pastda yo'nalishni ushlab turadi, 10 s gacha dead reckoning, GPS holatlari (03 §1.3.1). `LocationEngine` uchun 11 ta unit test (sakrash, eski fiksatsiya, tunnel va b.).
- `DriveService` (foreground, `location`): "OGOH faol · 87 km/soat" bildirishnomasi, 2 s da bir yangilanadi, "To'xtatish" amali. `BootReceiver`: BOOT_COMPLETED, QUICKBOOT, ilova yangilanganda; sozlama va ruxsatlar `AutoStartPolicy` da tekshiriladi.
- Onboarding: 5 qadam (joylashuv, fonda joylashuv, bildirishnomalar, overlay, batareya + telemetriya), berilgan ruxsatlar o'tkazib yuboriladi; `:core:datastore` sozlamalari.
- Ilova: onboarding'dan keyin xizmat ishga tushadi, vaqtinchalik ekranda GPS holati va tezlik (4-bosqichda haydash ekrani bilan almashadi).
- Ochiq qolgan: avto-start va "1 soat ekran o'chiq" faqat haqiqiy qurilmada tekshiriladi — tartib 11-hujjat §5.1 da.

## Bosqich 1 — Dizayn tizimi (2026-12-05)
- `:core:designsystem`: ranglar (ikkala mavzu + tungi rejim), Inter shkalasi (telefon/magnitola, M-ixcham ×0.8), bo'shliq, radius, motion tokenlari; 06 §9 dagi 23 komponentning barchasi.
- Ikonkalar: 16 ta Lucide + 9 ta maxsus kamera ikonkasi, `tools/icons/convert.sh` orqali Compose path data (chiziq qalinligi qurilmaga qarab 1.75/2).
- Debug ilovada "OGOH galereya" ikonkasi: barcha komponentlar, mavzu/qurilma/tungi rejim almashtirgichlari.
- Roborazzi skrinshot testlari: 12 bo'lim × telefon (2 mavzu) + magnitola = 36 ta rasm, repoda saqlanadi, CI tekshiradi.
- detekt qoidasi `DesignTokensOnly`: designsystem'dan tashqarida `Color(0x..)` va `16.dp`/`14.sp` taqiqlangan; kontrast talablari unit testda.
- Hujjat o'zgarishlari: yorug' mavzuda 3 ta rang kontrast uchun to'qroq qilindi; telefon VerifyPrompt'da tugmalar matn ostida.

## Bosqich 0 — Poydevor (2026-12-05)
- `android/`: 20 modulli Gradle loyiha (01 §2.2), version catalog, build-logic konvensiya plaginlari, Hilt, ktlint, detekt (`!!` taqiqi), bo'sh ekranli `:app`.
- `backend/`: Slim 4, `GET /v1/health` → `{"ok":true}`, JSON xato formati, `bin/migrate.php` (schema_migrations), `bin/cron.php` (jadval + flock), PHPUnit, PHPStan 6, PSR-12.
- `firmware/laser-module/`: PlatformIO ESP32-C3, status LED 1 Hz miltillaydi.
- CI: `android.yml` (artifact `ogoh-apk`), `backend.yml` (MySQL 8 da migratsiya + HTTP health), `firmware.yml` (artifact `ogoh-laser-fw`) — uchalasi yashil.
- Xarita: OpenFreeMap tanlandi (01 §2.4.1). Imzolash kaliti yaratildi; sirlarni egasi GitHub'da qo'yadi (`docs/SETUP.md`).
- Egasi bajaradigan qism: sirlarni qo'yish, APK ni telefonda ochish, hostingga deploy va `/v1/health` tekshiruvi.

## Bosqich -1 — Arxitektura (2026-12-05)
- Arxitektura hujjatlari yozildi: docs/01–11, CLAUDE.md, README.md.
- Ishchi nom: OGOH. Keyingi qadam: Bosqich 0.
