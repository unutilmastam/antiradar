# Changelog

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
