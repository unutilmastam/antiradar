# OGOH — O'zbekiston uchun professional antiradar

> Ishchi nom: **OGOH**. Paket: `uz.itcode.ogoh`. Nomni keyin o'zgartirish mumkin, faqat `docs/` va `applicationId` da almashtiriladi.

OGOH — Android magnitolalar va telefonlarda ishlaydigan antiradar ilovasi. U O'zbekiston yo'llaridagi statsionar kameralar, o'rtacha tezlik uchastkalari, ko'chma radarlar va YPX postlari haqida oldindan ogohlantiradi. Ixtiyoriy **OGOH Laser** moduli (ESP32 + IR fotodiod, Bluetooth LE) lazerli tezlik o'lchagichlarning nurini ushlaydi.

## Asosiy tamoyillar

1. **Baza o'zi to'ladi.** Kameralar 3 ta avtomatik manbadan keladi: OpenStreetMap importi, haydovchilar yuborgan nuqtalar va haydovchilar xatti-harakatidan (tormozlash) avtomatik aniqlash. Hammasi ishonch balli (confidence) bilan baholanadi, tasdiqlangani faol bazaga o'tadi.
2. **Soxta ogohlantirish — eng katta dushman.** Ogohlantirish dvigateli yo'nalish, yon masofa va histerezis bilan filtrlaydi. Maqsad: 100 km ga 1 tadan kam soxta ogohlantirish.
3. **Offline birinchi.** Butun baza qurilmada saqlanadi. Internet faqat yangilanish va jonli voqealar uchun kerak.
4. **Magnitola birinchi.** Google xizmatlarisiz qurilmalarda ham ishlaydi, 1024×600 ekranda ham, haydovchi bir qarashda o'qiydigan qilib.
5. **Dizayn — jim va aniq.** Rang faqat holatni bildiradi. Gradient, porlash, emoji, "AI uslubi" yo'q. Batafsil: [`docs/06-design-system.md`](docs/06-design-system.md).

## Hujjatlar

| # | Fayl | Mazmuni |
|---|------|---------|
| 00 | [CLAUDE.md](CLAUDE.md) | Claude Code uchun ish qoidalari — **har bosqich oldidan o'qiladi** |
| 01 | [docs/01-architecture.md](docs/01-architecture.md) | Umumiy arxitektura, modullar, texnologiyalar |
| 02 | [docs/02-data-pipeline.md](docs/02-data-pipeline.md) | Baza qanday avtomatik to'ladi: manbalar, ishonch modeli |
| 03 | [docs/03-alert-engine.md](docs/03-alert-engine.md) | Ogohlantirish dvigateli: algoritmlar, raqamlar |
| 04 | [docs/04-backend-api.md](docs/04-backend-api.md) | Server, API, cron vazifalar |
| 05 | [docs/05-database.md](docs/05-database.md) | MySQL va Room sxemalari |
| 06 | [docs/06-design-system.md](docs/06-design-system.md) | Ranglar, shriftlar, o'lchamlar, ikonkalar |
| 07 | [docs/07-screens.md](docs/07-screens.md) | Har bir ekran: joylashuv, holatlar, o'lchamlar |
| 08 | [docs/08-laser-module.md](docs/08-laser-module.md) | OGOH Laser moduli: sxema, firmware, BLE protokoli |
| 09 | [docs/09-voice.md](docs/09-voice.md) | Ovozli ogohlantirishlar: iboralar ro'yxati |
| 10 | [docs/10-roadmap.md](docs/10-roadmap.md) | Bosqichma-bosqich reja, har bosqichning qabul mezonlari |
| 11 | [docs/11-quality.md](docs/11-quality.md) | Sinov, simulyatsiya, metrikalar, magnitola mosligi |

## Repo tuzilmasi (Bosqich 0 da yaratiladi)

```
antiradar/
├── CLAUDE.md
├── README.md
├── docs/
├── android/                # Kotlin + Jetpack Compose, ko'p modulli Gradle loyiha
├── backend/                # PHP 8.2 + Slim 4 + MySQL (cPanel hosting)
│   ├── public/             # index.php, admin panel
│   ├── src/
│   ├── cron/
│   └── migrations/
├── firmware/
│   └── laser-module/       # PlatformIO, ESP32-C3
├── tools/
│   └── routes/             # Simulyatsiya uchun GPX marshrutlar
└── .github/workflows/      # APK, firmware va backend testlari
```

## Kompyutersiz ishlash

Loyiha egasining kompyuteri yo'q. Shuning uchun:
- APK **GitHub Actions** da yig'iladi: Actions → android → oxirgi ish → Artifacts → `ogoh-apk` (ichida `ogoh-release.apk`). Sozlash: [`docs/SETUP.md`](docs/SETUP.md).
- Firmware ham Actions da yig'iladi (`.bin`), modulga telefon orqali BLE OTA bilan yoziladi (Bosqich 9).
- Backend hostingga SSH ilovasi orqali `git pull` + `php bin/migrate.php` bilan chiqariladi.
