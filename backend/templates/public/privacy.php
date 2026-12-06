<?php
/** @var string $contact */

use Ogoh\Admin\View;

?>
<!doctype html>
<html lang="uz">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>OGOH — Maxfiylik siyosati</title>
<link rel="stylesheet" href="/assets/admin/admin.css">
</head>
<body>
<main class="narrow">
<h1>OGOH — Maxfiylik siyosati</h1>
<p class="muted">Kuchga kirgan sana: 2026-12-06</p>

<h2>Qisqacha</h2>
<p>OGOH hisob, ism, telefon raqami yoki elektron pochta so'ramaydi. To'liq marshrutingiz hech qachon serverga yuborilmaydi. Reklama yo'q, ma'lumotlar sotilmaydi.</p>

<h2>Qurilmada qoladigan ma'lumotlar</h2>
<ul>
  <li>Joylashuv (GPS) faqat qurilmada ishlatiladi: kameralarga masofani hisoblash uchun.</li>
  <li>Kamera bazasi, sozlamalar va yuborilishini kutayotgan xabarlar qurilma xotirasida.</li>
</ul>

<h2>Serverga yuboriladigan ma'lumotlar</h2>
<ul>
  <li><strong>Qurilma identifikatori</strong>: o'rnatishda tasodifiy yaratiladi, shaxsingiz bilan bog'lanmaydi. So'rovlarni imzolash va suiiste'molni cheklash uchun.</li>
  <li><strong>Xabarlaringiz va ovozlaringiz</strong> ("Xabar berish", "Bor/Yo'q"): o'sha paytdagi nuqta, yo'nalish va tezlik. Kamera bazasini yangilash uchun.</li>
  <li><strong>Atrofdagi jonli voqealar so'rovi</strong>: harakatda taxminan har daqiqada joriy nuqta yuboriladi; server uni saqlamaydi, faqat javob beradi.</li>
  <li><strong>Anonim telemetriya</strong> (sozlamada o'chiriladi): keskin tormozlash nuqtalari (vaqti soatgacha yaxlitlangan) va yo'l bo'laklari bo'yicha o'tishlar soni. Yangi kameralarni topish uchun.</li>
  <li><strong>Xato hisobotlari</strong>: ilova to'xtab qolsa — ilova versiyasi, Android versiyasi, qurilma modeli va xato matni. 30 kun saqlanadi.</li>
  <li><strong>Laser modul</strong>: lazer signali qayd etilgan nuqta ko'chma radar xabari sifatida yuboriladi. Impulslar yozuvi faqat ishlab chiquvchi belgilagan sinov qurilmalaridan qabul qilinadi.</li>
</ul>

<h2>Saqlash va himoya</h2>
<p>Ma'lumotlar O'zbekistondagi serverda saqlanadi, aloqa HTTPS orqali. Tormozlash voqealari 30 kun, so'rov hisoblagichlari 90 kun saqlanadi. Kamera bazasidagi umumlashtirilgan nuqtalar (qaysi qurilmadan kelgani ko'rsatilmasdan) boshqa foydalanuvchilarga ko'rsatiladi.</p>

<h2>Ruxsatlar</h2>
<p>Joylashuv — ogohlantirish uchun; bildirishnoma — fon rejimi uchun; boshqa ilovalar ustida ko'rsatish — navigator ustidagi panel uchun; Bluetooth — faqat laser modul ulanganda. Ruxsatlarni istalgan vaqtda Android sozlamalarida bekor qilishingiz mumkin.</p>

<h2>O'chirish</h2>
<p>Ilovani o'chirsangiz, qurilmadagi ma'lumotlar o'chadi va identifikator boshqa ishlatilmaydi.<?php if ($contact !== '') : ?> Serverdagi yozuvlarni o'chirishni so'rash uchun: <a href="mailto:<?= View::e($contact) ?>"><?= View::e($contact) ?></a>.<?php endif; ?></p>

<h2>Xarita ma'lumotlari</h2>
<p>© OpenStreetMap contributors (ODbL), © OpenFreeMap, © OpenMapTiles.</p>

<hr>

<h1 lang="ru">OGOH — Политика конфиденциальности</h1>
<div lang="ru">
<p>OGOH не требует аккаунта, имени, телефона или почты. Полный маршрут никогда не отправляется на сервер. Рекламы нет, данные не продаются.</p>
<h2>Что остаётся на устройстве</h2>
<p>Местоположение используется только на устройстве для расчёта расстояния до камер. База камер, настройки и неотправленные сообщения хранятся в памяти устройства.</p>
<h2>Что отправляется на сервер</h2>
<ul>
  <li><strong>Идентификатор устройства</strong> — случайный, не связан с вашей личностью; нужен для подписи запросов и защиты от злоупотреблений.</li>
  <li><strong>Ваши сообщения и голоса</strong> («Сообщить», «Есть/Нет») — точка, направление и скорость в этот момент.</li>
  <li><strong>Запрос событий рядом</strong> — во время движения примерно раз в минуту отправляется текущая точка; сервер её не сохраняет.</li>
  <li><strong>Анонимная телеметрия</strong> (отключается в настройках) — точки резкого торможения (время округлено до часа) и число проездов по участкам дорог.</li>
  <li><strong>Отчёты об ошибках</strong> — версия приложения и Android, модель устройства, текст ошибки; хранятся 30 дней.</li>
  <li><strong>Лазерный модуль</strong> — точка срабатывания отправляется как сообщение о мобильном радаре; записи импульсов принимаются только с тестовых устройств разработчика.</li>
</ul>
<h2>Хранение и защита</h2>
<p>Данные хранятся на сервере в Узбекистане, связь только по HTTPS. События торможения хранятся 30 дней, счётчики запросов — 90 дней.</p>
<h2>Разрешения</h2>
<p>Местоположение — для предупреждений; уведомления — для фоновой работы; поверх других приложений — для панели над навигатором; Bluetooth — только для лазерного модуля. Разрешения можно отозвать в настройках Android.</p>
<h2>Удаление</h2>
<p>При удалении приложения данные на устройстве удаляются, идентификатор больше не используется.<?php if ($contact !== '') : ?> Запрос на удаление записей на сервере: <a href="mailto:<?= View::e($contact) ?>"><?= View::e($contact) ?></a>.<?php endif; ?></p>
</div>
</main>
</body>
</html>
