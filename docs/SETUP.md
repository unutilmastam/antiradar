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

`USER` — cPanel foydalanuvchi nomi, `api.ogoh.uz` — tanlangan subdomen (01-hujjat §3).

1. **PHP versiyasi.** cPanel → *MultiPHP Manager* → subdomen uchun **PHP 8.2** yoki yangiroq.
2. **Baza.** cPanel → *MySQL Database Wizard*: baza `USER_ogoh`, foydalanuvchi `USER_ogoh`, kuchli parol, **ALL PRIVILEGES**. Parolni saqlab qo'ying.
3. **Kod.** cPanel → *Git Version Control* → **Create**:
   - Clone URL: `https://github.com/unutilmastam/antiradar.git`
   - Repository Path: `/home/USER/ogoh`
4. **Subdomen.** cPanel → *Domains* → **Create A New Domain**: `api.ogoh.uz`, Document Root: `ogoh/backend/public` ("Share document root" belgisini olib tashlang). `src/`, `storage/`, `.env` document root'dan tashqarida qoladi.
5. **SSL.** cPanel → *SSL/TLS Status* → **Run AutoSSL**.
6. **Bog'liqliklar va migratsiya.** cPanel → *Terminal* (yo'q bo'lsa — telefondagi SSH ilovasi, masalan Termius, hostmaster bergan SSH ma'lumotlari bilan):
   ```sh
   cd ~/ogoh/backend
   php -v                       # 8.2+ bo'lishi kerak; aks holda: /opt/cpanel/ea-php82/root/usr/bin/php
   # composer yo'q bo'lsa, bir marta o'rnatiladi:
   mkdir -p ~/bin && php -r "copy('https://getcomposer.org/installer','composer-setup.php');" \
     && php composer-setup.php --install-dir=$HOME/bin --filename=composer && rm composer-setup.php
   ~/bin/composer install --no-dev -o
   cp .env.example .env && chmod 600 .env
   php -r "echo base64_encode(random_bytes(32)), PHP_EOL;"   # chiqqan qatorni APP_KEY ga qo'ying
   ```
7. **`.env` ni to'ldirish.** cPanel → *File Manager* → `ogoh/backend/.env` → **Edit** (yashirin fayllarni ko'rsatish: *Settings → Show Hidden Files*). `DB_NAME`, `DB_USER`, `DB_PASS`, `APP_KEY` ni yozing.
8. **Migratsiya:** Terminal'da `cd ~/ogoh/backend && php bin/migrate.php` → `Nothing to migrate.` yoki `Applied: ...`.
9. **Tekshiruv:** brauzerda `https://api.ogoh.uz/v1/health` → `{"ok":true}`.
10. **Admin yaratish:** Terminal'da `cd ~/ogoh/backend && php bin/admin.php create <login>`; parol so'raladi (kamida 12 belgi, yozganda ko'rinmaydi). Chiqqan 2FA kalitini telefondagi autentifikator ilovasiga (Google Authenticator, Aegis va h.k.) qo'lda kiriting. Panel: `https://api.ogoh.uz/admin`. Parol yoki telefon yo'qolsa: `php bin/admin.php reset <login>`.
11. **Birinchi OSM importi** (keyin cron o'zi kuniga 1 marta bajaradi): Terminal'da `cd ~/ogoh/backend && php bin/job.php osm-import && php bin/job.php score && php bin/job.php snapshot-build`. Natija: `osm-import: ran: N objects; ...`.

### Keyingi yangilanishlar
cPanel → *Git Version Control* → **Manage** → *Pull or Deploy* → **Update from Remote**, keyin Terminal'da:
```sh
cd ~/ogoh/backend && ~/bin/composer install --no-dev -o && php bin/migrate.php
```

## 4. Cron (bitta yozuv)
cPanel → *Cron Jobs* → *Common Settings*: **Once Per Minute (\* \* \* \* \*)**. Command:
```
/usr/local/bin/php /home/USER/ogoh/backend/bin/cron.php >/dev/null 2>&1
```
`/usr/local/bin/php` 8.2 dan eski bo'lsa, `/opt/cpanel/ea-php82/root/usr/bin/php` yozing.

Tekshiruv: 2–3 daqiqadan keyin *File Manager* → `ogoh/backend/storage/logs/cron-heartbeat.txt` — ichidagi vaqt har daqiqada yangilanadi. Vazifalar (04-hujjat §4) `bin/cron.php` ichida bosqichma-bosqich qo'shiladi; cron yozuvi o'zgarmaydi.

## 5. Firmware
**Actions → firmware** → oxirgi ish → **Artifacts → ogoh-laser-fw** (`ogoh-laser.bin`, `bootloader.bin`, `partitions.bin`). Modulga yozish usuli (BLE OTA) 9-bosqichda qo'shiladi.

## 6. Sirlar ro'yxati (to'liq)
| Qayerda | Nom | Nima uchun | Bosqich |
|---|---|---|---|
| GitHub Secrets | `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | Release APK imzosi | 0 |
| Server `.env` | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS` | MySQL | 0 |
| Server `.env` | `APP_KEY` | Qurilma sirlarini shifrlash (AES-256-GCM) | 3 |
