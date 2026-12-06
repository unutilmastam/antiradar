# SETUP — sirlar, birinchi deploy, cron

Barcha qadamlar telefon yoki iPad brauzeridan bajariladi. Kompyuter kerak emas.

## 1. GitHub sirlari (APK imzolash)

Imzolash kaliti (keystore) Claude Code muhitida `keytool` bilan yaratilgan va egasiga 4 ta qiymat sifatida berilgan. Keystore repoga va Actions artifaktlariga **hech qachon** tushmaydi (repo ochiq).

| Sir nomi | Qiymati |
|---|---|
| `KEYSTORE_BASE64` | Keystore fayli, base64 matn (~5,7 KB, bitta qator) |
| `KEYSTORE_PASSWORD` | Keystore paroli |
| `KEY_ALIAS` | `ogoh` |
| `KEY_PASSWORD` | Kalit paroli (keystore paroli bilan bir xil, PKCS12) |

Qo'yish:
1. Brauzerda `github.com/unutilmastam/antiradar` → **Settings** (telefonda "Desktop site" rejimini yoqing, aks holda menyu ko'rinmasligi mumkin).
2. **Secrets and variables → Actions → New repository secret**.
3. Har bir sir uchun: *Name* — jadvaldagi nom, *Secret* — qiymat (bo'sh joy va yangi qatorsiz). **Add secret**.
4. **Actions → android → Run workflow** (yoki keyingi push). Endi artifaktda `ogoh-release.apk` bo'ladi. Sirlar bo'lmasa — `ogoh-debug.apk`.

**Zaxira nusxa — majburiy.** 4 ta qiymatni parol menejeriga (yoki shifrlangan shaxsiy joyga) saqlang. Kalit yo'qolsa, o'rnatilgan ilovani yangilab bo'lmaydi — foydalanuvchilar o'chirib, qayta o'rnatishi kerak bo'ladi. Kalitni hech kimga yubormang, chatga yoki issue'ga yozmang.

Sertifikat SHA-256 barmoq izi (tekshirish uchun):
`A4:5C:96:24:F6:76:9D:EC:DB:E9:1C:3A:D0:B5:1C:C0:CC:38:D6:2B:59:59:E9:87:99:57:2E:50:BE:E0:7D:60`

## 2. APK ni telefonga o'rnatish
1. **Actions → android** → oxirgi yashil ish → pastda **Artifacts → ogoh-apk** (zip yuklanadi).
2. Zip ichidagi `.apk` ni oching. Android "Noma'lum manbalardan o'rnatish"ga ruxsat so'raydi — brauzer yoki fayl menejeri uchun ruxsat bering.
3. Debug va release APK yonma-yon o'rnatiladi (debug paketi `uz.itcode.ogoh.debug`).

## 3. Hostingga birinchi deploy (hostmaster.uz, cPanel)

Kod serverga GitHub Actions orqali FTP bilan yuklanadi: kutubxonalar CI'da o'rnatiladi, serverda Terminal va composer kerak emas. `USER` — cPanel foydalanuvchi nomi.

1. **PHP versiyasi.** cPanel → *MultiPHP Manager* → `ogoh.itcode.uz` uchun **PHP 8.2** yoki yangiroq.
2. **Baza.** cPanel → *MySQL Database Wizard*: baza `USER_ogoh`, foydalanuvchi `USER_ogoh`, kuchli parol, **ALL PRIVILEGES**.
3. **Subdomen.** cPanel → *Domains* → **Create A New Domain**: `ogoh.itcode.uz`, Document Root: `ogoh/backend/public` ("Share document root" belgisini olib tashlang). `src/`, `storage/`, `.env` document root'dan tashqarida qoladi.
4. **SSL.** cPanel → *SSL/TLS Status* → **Run AutoSSL**.
5. **FTP hisobi.** cPanel → *FTP Accounts*: foydalanuvchi `deploy`, kuchli parol, **Directory: `ogoh`** (ya'ni `/home/USER/ogoh`). FTP server nomi shu sahifadagi *Configure FTP Client* da (odatda `ftp.itcode.uz` yoki server nomi).
6. **GitHub sirlari** (§1 dagi kabi *Settings → Secrets and variables → Actions*):

   | Nom | Qiymat |
   |---|---|
   | `FTP_HOST` | FTP server nomi |
   | `FTP_USER` | `deploy@itcode.uz` (cPanel ko'rsatgan to'liq nom) |
   | `FTP_PASSWORD` | FTP paroli |
   | `DB_NAME`, `DB_USER`, `DB_PASS` | 2-qadamdagi baza ma'lumotlari |

7. **Deploy.** *Actions → backend → Run workflow* (branch tanlab). Testlar o'tgach `deploy` ishi kodni `ogoh/backend` ga yuklaydi. Birinchi marta serverda `.env` yo'q bo'lsa, ish uni sirlardan yaratadi va `APP_KEY` ni **o'zi tasodifiy hosil qiladi** (kalit faqat serverda qoladi, GitHub'da ham, logda ham yo'q). Mavjud `.env` hech qachon qayta yozilmaydi: `APP_KEY` o'zgarsa qurilmalar qayta ro'yxatdan o'tishi kerak bo'ladi.
8. **Cron** (§4) — migratsiyalar shu orqali bajariladi.
9. **Tekshiruv:** 1–2 daqiqadan keyin brauzerda `https://ogoh.itcode.uz/v1/health` → `{"ok":true}`.
10. **Admin yaratish.** Birinchi deploy `storage/admin-setup.txt` faylini yozadi. cPanel → *File Manager* → `ogoh/backend/storage/admin-setup.txt` ni oching, ichidagi kodni nusxalang. Brauzerda `https://ogoh.itcode.uz/admin/setup` → kod, login, parol (kamida 12 belgi). Chiqqan 2FA kalitini autentifikator ilovasiga (Google Authenticator, Aegis) kiriting. Admin yaratilgach sahifa o'chadi va fayl o'chiriladi. Terminal bo'lsa, `php bin/admin.php create <login>` ham ishlaydi; parol tiklash: `php bin/admin.php reset <login>`.
11. **OSM importi** cron bilan har kecha 02:00–05:00 (UTC) avtomatik bajariladi; birinchi kechadan keyin baza to'ladi.

### Keyingi yangilanishlar
`main` ga har push'da (yoki *Run workflow* bilan) testlar o'tsa avtomatik deploy bo'ladi. Yangi migratsiyalarni keyingi cron daqiqasi qo'llaydi; natija `storage/logs/cron.log` da (`migrate: ...`).

## 4. Cron (bitta yozuv)
cPanel → *Cron Jobs* → *Common Settings*: **Once Per Minute (\* \* \* \* \*)**. Command:
```
/usr/local/bin/php /home/USER/ogoh/backend/bin/cron.php >/dev/null 2>&1
```
`/usr/local/bin/php` 8.2 dan eski bo'lsa, `/opt/cpanel/ea-php82/root/usr/bin/php` yozing.

Tekshiruv: 2–3 daqiqadan keyin *File Manager* → `ogoh/backend/storage/logs/cron-heartbeat.txt` — ichidagi vaqt har daqiqada yangilanadi.

### 4.1 Ilova yangilanishi (Play'siz)
`android` ishi `main` ga push'da yoki *Run workflow* da imzolash va FTP sirlari bo'lsa, release APK ni `ogoh/backend/public/downloads/` ga va `storage/app/latest.json` ni yuklaydi. Ilovalar `GET /v1/app/latest` orqali yangi versiyani ko'radi va o'rnatishni taklif qiladi (SHA-256 tekshiriladi).

## 5. Firmware
**Actions → firmware** → oxirgi ish → **Artifacts → ogoh-laser-fw** (`ogoh-laser.bin`, `bootloader.bin`, `partitions.bin`). Birinchi yozish USB orqali (esptool, bir marta); keyingilari ilovadan: Sozlamalar → Laser modul → Firmware → "Yangilash" → `ogoh-laser.bin` faylini tanlang.

## 6. Sirlar ro'yxati (to'liq)
| Qayerda | Nom | Nima uchun | Bosqich |
|---|---|---|---|
| GitHub Secrets | `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | Release APK imzosi | 0 |
| Server `.env` | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS` | MySQL | 0 |
| Server `.env` | `APP_KEY` | Qurilma sirlarini shifrlash (AES-256-GCM); birinchi deploy o'zi yaratadi | 3 |
| GitHub Secrets | `FTP_HOST`, `FTP_USER`, `FTP_PASSWORD` | Deploy va APK nashri | 11 |
| GitHub Secrets | `DB_NAME`, `DB_USER`, `DB_PASS` | Birinchi deploy `.env` yaratishi uchun | 11 |
