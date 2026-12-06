# Play Store listing (Bosqich 11)

Play Console'ga qo'lda ko'chiriladi. Cheklovlar: nom ≤ 30, qisqa tavsif ≤ 80, to'liq tavsif ≤ 4000 belgi. Uslub 06-hujjatdagidek: neytral, undov belgisiz, "eng yaxshi", "№1" kabi da'volarsiz (Play siyosati ham taqiqlaydi).

Kategoriya: **Avto va transport**. Kontent reytingi: hamma uchun. Reklama: yo'q.
Maxfiylik siyosati: `https://ogoh.itcode.uz/privacy`.

## O'zbekcha (uz)

**Nom:** OGOH — kamera ogohlantirish

**Qisqa tavsif:** Yo'ldagi tezlik kameralari va o'rtacha tezlik uchastkalari haqida ovozli ogohlantirish

**To'liq tavsif:**
```
OGOH haydovchini oldindagi tezlik kameralari, o'rtacha tezlik uchastkalari va boshqa nazorat nuqtalari haqida oldindan ogohlantiradi.

Asosiy imkoniyatlar
• Statsionar kameralar, svetofor va tasma kameralari, o'rtacha tezlik uchastkalari
• Haydovchilar xabar bergan ko'chma radar va post nuqtalari (jonli qatlam)
• Tezlik chegarasi va masofa ovozda, o'zbek va rus tillarida
• Navigator ustida kichik panel: Yandex, Google Maps va boshqa ilovalar bilan birga ishlaydi
• Internetsiz ishlaydi: kameralar bazasi qurilmada saqlanadi, yangilanishlar fonda yuklanadi
• Mamlakat paketlari: O'zbekiston, Qozog'iston, Qirg'iziston, Tojikiston, Rossiya
• Android magnitolalar uchun yirik shrift va katta tugmalar, avtomatik ishga tushish
• Ixtiyoriy laser modul (OGOH Laser) bilan laser tezlik o'lchagichlardan ogohlantirish

Maxfiylik
Ro'yxatdan o'tish talab qilinmaydi. Ilova ism, telefon raqami yoki kontaktlarni so'ramaydi. Joylashuv faqat ogohlantirish uchun qurilmada ishlatiladi; anonim tormozlash statistikasi sozlamalarda o'chiriladi.

OGOH qoidabuzarlikka chaqirmaydi: maqsad — tezlik chegarasini o'z vaqtida eslatish va xavfsiz haydash.
```

## Русский (ru)

**Название:** OGOH — камеры на дороге

**Краткое описание:** Голосовые предупреждения о камерах скорости и участках средней скорости

**Полное описание:**
```
OGOH заранее предупреждает водителя о камерах скорости, участках контроля средней скорости и других точках контроля впереди.

Возможности
• Стационарные камеры, камеры на светофорах и полосах, участки средней скорости
• Мобильные радары и посты по сообщениям водителей (живой слой)
• Ограничение скорости и расстояние голосом, на узбекском и русском
• Небольшая панель поверх навигатора: работает вместе с Яндекс, Google Maps и другими
• Работает без интернета: база камер хранится на устройстве, обновления загружаются в фоне
• Пакеты стран: Узбекистан, Казахстан, Кыргызстан, Таджикистан, Россия
• Для Android-магнитол: крупный шрифт, большие кнопки, автозапуск
• С дополнительным лазерным модулем (OGOH Laser) предупреждает о лазерных измерителях скорости

Конфиденциальность
Регистрация не нужна. Приложение не запрашивает имя, номер телефона или контакты. Местоположение используется на устройстве только для предупреждений; анонимную статистику торможений можно отключить в настройках.

OGOH не призывает нарушать правила: цель — вовремя напомнить об ограничении скорости.
```

## Grafika (egasi tayyorlaydi)
- Ikonka 512×512 (`app/src/main/res` dagi vektordan eksport).
- Feature graphic 1024×500: faqat logotip va nom, gradientsiz (06-hujjat).
- Skrinshotlar: telefon (portret) 4 ta va 7"/10" planshet (landshaft, magnitola o'rnida) 4 ta — Haydash, Xarita, Xabar berish, Sozlamalar. Roborazzi skrinshotlari (`feature/drive/src/test/screenshots/`) asos bo'ladi.

## Play ruxsatlari bo'yicha izohlar (Console so'rovnomasi)
- **Fon joylashuvi:** ilova ekran o'chiq yoki boshqa ilova ochiq paytda ogohlantiradi; foreground service (`location`) bildirishnoma bilan.
- **`REQUEST_INSTALL_PACKAGES`:** faqat Play'siz o'rnatilgan buildlar uchun o'z-o'zini yangilash. Play versiyasida bu ruxsat va yangilash qatori olib tashlanishi kerak (Play siyosati) — Play'ga chiqishdan oldin alohida `play` flavor qilinadi.
- **Overlay:** navigator ustidagi panel, foydalanuvchi sozlamada yoqadi.
