# Batareya profillash (Bosqich 11)

Maqsad (11-hujjat §4): **telefonda, ekran o'chiq, haydash davomida ≤ 4% / soat.** Magnitolalarda batareya yo'q, lekin xuddi shu o'lchov qizib ketish va sekinlashishni ko'rsatadi.

## Asosiy iste'molchilar va dizayndagi chegaralar
| Manba | Qanday cheklangan |
|---|---|
| GPS (`GPS_PROVIDER`) | Doimiy 1 Hz, mashina turganda ham. Agar o'lchov 4% dan oshsa, birinchi nomzod: 2 daqiqa turganda 5 s oralig'iga o'tish. |
| Fon xizmati | Bitta foreground service; overlay faqat OGOH ekrani yopiq paytda ko'rinadi, ekran o'chiq paytda chizish yo'q (tizim). |
| Tarmoq | `/v1/live` jadval va masofa bo'yicha (`LivePolicy`), simulyatsiyada so'ralmaydi; delta va outbox — WorkManager, faqat tarmoq bo'lsa. |
| BLE laser modul | Faqat juftlangan modul bo'lsa; ulanmagan paytda 10 s da bir urinish (08 §4.7). |
| Ovoz | Audio fokus faqat ogohlantirish paytida (`GAIN_TRANSIENT_MAY_DUCK`), keyin qaytariladi. |
| Sinov jurnali | Standart o'chiq; yoqilganda sekundiga 1 qator, buferlab yoziladi. |

## O'lchash (kompyutersiz)
1. Telefon 100% gacha zaryadlanadi, zaryadlagichdan uziladi; boshqa ilovalar yopiladi.
2. Sozlamalar → Batareya → batareya foizi yozib olinadi, OGOH yoqiladi, ekran o'chiriladi.
3. ≥ 1 soat haydash (yoki simulyatsiya emas, haqiqiy yo'l — GPS haqiqiy ishlashi kerak).
4. Yakuniy foiz va Android "Batareya ishlatilishi" ekranidagi OGOH ulushi skrinshot qilinadi.
5. Natija `docs/field-tests/` dagi hisobotning "Batareya" qatoriga yoziladi: `(boshlang'ich − yakuniy) / soat`.

Kompyuter bo'lsa (ixtiyoriy): `adb shell dumpsys batterystats --reset`, haydash, `adb bugreport` → Battery Historian. Uyg'otish qulflari (wakelock) va GPS vaqti alohida ko'rinadi.

## Natijalar
| Sana | Qurilma | Android | Soat | Iste'mol | OGOH ulushi | Izoh |
|---|---|---|---|---|---|---|
