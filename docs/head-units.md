# Magnitolalar moslik ro'yxati

Har bir qurilma birinchi haqiqiy sinovda 11-hujjat §5.1 tartibida tekshiriladi va shu yerga yoziladi. Belgilar: **ha** / **yo'q** / **qisman** (izohda nima ishlamadi).

## Qanday to'ldiriladi
1. Qurilma ma'lumoti: Sozlamalar → Telefon haqida (Android versiyasi, model). Protsessor va RAM — magnitola "Factory"/"Info" bo'limidan.
2. APK o'rnatiladi (Actions artifakti yoki `https://ogoh.itcode.uz/downloads/`), onboarding tugatiladi.
3. §5.1 dagi 5 ta tekshiruv + quyidagi ustunlar.
4. Muammo bo'lsa — `docs/field-tests/` dagi hisobotga havola.

| Qurilma (brend, model) | Android | SoC / RAM | Avto-start | Ekran o'chiq GPS | Tunnel holati | Overlay navigator ustida | Ovoz (navigator ovozi bilan birga) | BLE laser modul | O'z-o'zini yangilash | Sana | Izoh |
|---|---|---|---|---|---|---|---|---|---|---|---|
| _misol: Teyes CC3_ | 10 | UIS7862 / 4 GB | | | | | | | | | |

## Ma'lum xususiyatlar (umumiy)
- Ko'p magnitolalarda "qattiq uyqu" (ACC o'chganda RAM saqlanadi): avto-start `BOOT_COMPLETED` o'rniga ACC yoqilishida kelmasligi mumkin. Bunday holda magnitolaning "Avto-ishga tushirish ilovalari" ro'yxatiga OGOH qo'shiladi.
- Ba'zi firmware'lar fon ilovalarni "tozalaydi" (task killer). Ilova "Oq ro'yxat"ga (whitelist) qo'shilishi kerak; nomi brendga qarab farq qiladi.
- Ichki GPS'i yo'q yoki kuchsiz magnitolalar: tashqi GPS antenna ulanganini tekshiring; holat paneli "GPS signali yo'q" ko'rsatadi.
