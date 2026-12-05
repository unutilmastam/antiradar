# CLAUDE.md — OGOH loyihasida ishlash qoidalari

Bu fayl Claude Code uchun. Har bir sessiya boshida to'liq o'qing.

## Loyiha egasi haqida
- Kompyuteri yo'q: telefon va iPad'dan ishlaydi. **Hamma narsa GitHub Actions orqali yig'ilishi shart.** Lokal yig'ishni talab qiladigan qadamni hech qachon taklif qilmang.
- Hosting: hostmaster.uz, cPanel shared hosting (VPS yo'q). Node, Docker, Redis, doimiy ishlovchi worker **yo'q**. Faqat PHP 8.2+, MySQL/MariaDB, cron.
- Muloqot tili: o'zbek (lotin). Kod, izohlar, commit xabarlari: ingliz tilida.

## Ish tartibi
1. Faqat [`docs/10-roadmap.md`](docs/10-roadmap.md) dagi **joriy bosqichni** bajaring. Keyingi bosqichga o'tmang.
2. Bosqichni boshlashdan oldin unga tegishli hujjatlarni o'qing (har bosqichda ro'yxat bor).
3. Bosqich tugadi deyish uchun: uning barcha qabul mezonlari bajarilgan, CI yashil, APK artifakti yig'ilgan bo'lishi kerak.
4. Hujjatga zid qaror kerak bo'lsa, avval hujjatni yangilang (alohida commit, sababi bilan), keyin kodni yozing.
5. Har bosqich oxirida `docs/CHANGELOG.md` ga 3–6 qatorlik xulosa qo'shing.

## Qat'iy qoidalar

### Arxitektura
- Modullar orasidagi bog'liqlik [`docs/01-architecture.md`](docs/01-architecture.md) dagi grafikka mos bo'lishi kerak. `:engine:*` modullari **sof Kotlin** (Android importi yo'q) bo'lib qoladi.
- Ruxsat etilgan kutubxonalar ro'yxati 01-hujjatda. Yangi kutubxona qo'shish uchun hujjatga sabab yozilishi kerak.
- Google Play Services **majburiy emas**. Joylashuv `LocationManager` (GPS_PROVIDER) orqali olinadi. GMS bor bo'lsa ham fused provider ishlatilmaydi (magnitolalarda xatti-harakat bir xil bo'lishi uchun).

### Dizayn
- Faqat `:core:designsystem` dagi tokenlar ishlatiladi. Kodda `Color(0x...)`, `.dp` raqamlari to'g'ridan-to'g'ri **yozilmaydi** (designsystem modulining ichidan tashqari).
- Taqiqlangan: gradientlar, soyali porlash (glow), blur/glassmorphism, emoji, 16dp dan katta burchak radiusi, "bouncy" animatsiyalar, ma'nosiz illyustratsiyalar, bitta ekranda 2 dan ortiq urg'u rangi.
- Har bir yangi komponent `ComponentGalleryScreen` (debug) ga qo'shiladi.

### Kod sifati
- Kotlin: ktlint + detekt CI da. `!!` taqiqlangan (testlardan tashqari).
- Ogohlantirish dvigateli va ishonch modeli o'zgarsa, unit testlar va kamida bitta GPX simulyatsiya testi qo'shiladi.
- Backend: PHP strict types, PSR-12, PHPUnit. SQL faqat prepared statement bilan.
- Sirlar (keystore, API kalitlar, DB parol) faqat GitHub Secrets va serverdagi `.env` da. Repoga hech qachon commit qilinmaydi.

### Matnlar
- Barcha UI matnlari `strings.xml` da. Asosiy til: `uz` (lotin). Ikkinchi: `ru`. Kirill o'zbekcha: keyinroq.
- Uslub: qisqa, buyruq maylida emas, neytral. "Oldinda kamera" — ha. "Diqqat!!! Kamera!" — yo'q. Undov belgisi ishlatilmaydi.

### Commitlar
- Conventional Commits: `feat(engine): ...`, `fix(backend): ...`, `docs: ...`.
- Bitta commit — bitta mantiqiy o'zgarish.
