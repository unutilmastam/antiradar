# BLE UUID'lar — OGOH Laser moduli

9-bosqich boshida bir marta tasodifiy yaratilgan (UUIDv4), **o'zgartirilmaydi** — eski modullar va ilovalar mos qolishi uchun. Xarakteristikalar servis UUID ining 3–4 baytlarini almashtirib olinadi.

| Nomi | UUID | Xususiyat | Format |
|---|---|---|---|
| Servis | `DBAA0000-E723-40D0-9FA7-0D910D92CA9D` | — | — |
| EVENT | `DBAA0001-E723-40D0-9FA7-0D910D92CA9D` | notify | 08 §4.1 |
| STATUS | `DBAA0002-E723-40D0-9FA7-0D910D92CA9D` | read, notify | 08 §4.2 |
| CONFIG | `DBAA0003-E723-40D0-9FA7-0D910D92CA9D` | read, write | 08 §4.3 |
| COMMAND | `DBAA0004-E723-40D0-9FA7-0D910D92CA9D` | write | 08 §4.4 |
| RAW | `DBAA0005-E723-40D0-9FA7-0D910D92CA9D` | notify | 08 §4.5 |
| OTA_CTRL | `DBAA0006-E723-40D0-9FA7-0D910D92CA9D` | write, notify | 08 §4.6 |
| OTA_DATA | `DBAA0007-E723-40D0-9FA7-0D910D92CA9D` | write-no-response | 08 §4.6 |

Reklama: qurilma nomi `OGOH-L-XXXX`, reklama paketida servis UUID bor — ilova shu UUID bo'yicha filtrlab skanerlaydi.
