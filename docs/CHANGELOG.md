# Changelog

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
