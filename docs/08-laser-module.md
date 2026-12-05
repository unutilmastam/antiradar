# 08 — OGOH Laser moduli

Ixtiyoriy qo'shimcha qurilma. Lazerli tezlik o'lchagichlar (LIDAR) nurini **passiv** qabul qiladi va telefon/magnitolaga BLE orqali xabar beradi.

> **Qonuniy chegara:** modul faqat qabul qiladi. Hech qanday nur yoki radio signal chiqarmaydi, o'lchagichga xalaqit bermaydi. Jammer (bo'g'uvchi) funksiyasi **hech qachon qo'shilmaydi**.

> **Halol cheklov:** lazer nuri tor (100 m da ~30 sm). Detektor ko'pincha nur mashinaga tekkanda ishlaydi — ya'ni o'lchov allaqachon bo'layotgan bo'lishi mumkin. Modul baza ogohlantirishlarini **to'ldiradi**, almashtirmaydi. Foyda: oldingi mashinaga qaratilgan nurning tarqalgan qismini sezish va bazaga ko'chma lazer joyini avtomatik qo'shish.

## 1. Fizik asos
- Ko'pchilik lazerli tezlik o'lchagichlar **~905 nm** infraqizil to'lqin uzunligida, nanosekundli impulslar bilan, sekundiga yuzlab–minglab impuls takrorlanish chastotasida (PRF) ishlaydi.
- Aniq PRF qiymatlari qurilma modeliga bog'liq. O'zbekistonda ishlatiladigan modellarning imzolari **sinov orqali** yig'iladi (§5.3 "o'rganish rejimi").

## 2. Apparat (Rev A — prototip)

### 2.1 Blok sxema
```
 [IR filtr oyna] → [PIN fotodiod] → [TIA] → [HPF] → [Komparator] → [Impuls cho'zgich] → ESP32-C3 GPIO (interrupt)
                                                         ▲                                    │
                                                    [DAC/PWM porog]◄──────────────────────────┤
                                                                                              ├→ BLE → Ilova
 12 V (avto) → [TVS + teskari qutb himoyasi] → [Buck 12→5 V] → [LDO 3.3 V] ──────────────────┘
```

### 2.2 Komponentlar (taxminiy; sinovda yakunlanadi)
| Blok | Tanlov | Izoh |
|---|---|---|
| MCU | ESP32-C3 (masalan, ESP32-C3-MINI-1 moduli) | BLE 5, arzon, USB-C orqali dasturlash |
| Fotodiod | Tez kremniy PIN fotodiod, ~900 nm da sezgir, katta yuzali (masalan, OSRAM SFH 2701 yoki Hamamatsu S-seriya sinfidan). Prototip: BPW34 | 2 dona old (keng ko'rish burchagi uchun), 1 dona orqa (ixtiyoriy) |
| Optik filtr | 850–950 nm o'tkazuvchi IR filtr (yoki qora akril IR oyna) | Kunduzgi yorug'likni kesadi |
| TIA | Tez op-amp, GBW ≥ 100 MHz (masalan, OPA356 / ADA4817 sinfi) | Nanosekundli impulslar uchun |
| Komparator | Tez komparator (masalan, TLV3501 sinfi) | |
| Impuls cho'zgich | Monostabil (masalan, 74LVC1G123), ~2 µs | ESP32 GPIO nanosekundli impulsni ko'rmaydi, shuning uchun cho'ziladi |
| Porog | ESP32 PWM + RC filtr → komparator porogi | Avtomatik sezgirlik (§3.2) |
| Quvvat | 12→5 V buck (≥ 1 A), 3.3 V LDO, TVS (SMBJ24A sinfi), teskari qutb himoyasi | Avto tarmog'ida 40 V gacha impulslar bo'ladi |
| Indikator | 1 ta LED (holat), ixtiyoriy buzzer | Telefon ulanmagan bo'lsa ham ogohlantirish uchun |

PCB: 2 qatlam, analog va raqamli yer ajratilgan, fotodiod–TIA yo'li ≤ 10 mm, ekranlangan. Korpus: old shisha yuqori qismiga, fotodiodlar oldinga qaragan.

### 2.3 Rev B (keyin)
- Dvigatel ishlayotganini kuchlanish bo'yicha aniqlab (> 13.2 V) avtomatik uyg'onish.
- Ixtiyoriy K/Ka radar qabul qilgich platasini ulash uchun UART kengaytma (protokol §4 bilan bir xil voqea turi `RADAR`).

## 3. Firmware (`firmware/laser-module`, PlatformIO, Arduino-ESP32 yoki ESP-IDF)

### 3.1 Impulslarni ushlash
- GPIO interrupt (rising edge) → `esp_timer_get_time()` (µs) halqa buferga (512 element).
- Har 50 ms tahlil: oxirgi 500 ms dagi impulslar.

### 3.2 Avtomatik porog (shovqinga moslashish)
- Har 2 s: impulslar 500 ms da > 2000 bo'lsa (shovqin) → porogni 5% ko'tarish; 10 s davomida 0 bo'lsa → 2% tushirish. Chegaralar sezgirlik sozlamasiga bog'liq (Past/O'rta/Yuqori).

### 3.3 Tasnif (klassifikator)
Paketni **LASER** deb belgilash shartlari:
| Shart | Qiymat (boshlang'ich, sozlanadi) |
|---|---|
| Paketdagi impulslar soni | ≥ 8 |
| Impulslar orasidagi interval (IPI) | 0.2 ms … 10 ms (≈ 100 Hz … 5 kHz PRF) |
| IPI barqarorligi | variatsiya koeffitsienti ≤ 15% (yoki ma'lum imzoga mos, §3.4) |
| Paket davomiyligi | ≥ 30 ms |

Rad etiladigan manbalar:
| Manba | Belgisi | Filtr |
|---|---|---|
| Quyosh / chiroq miltillashi | 100/120 Hz, uzun impulslar | Cho'zgichdan oldingi impuls kengligi > 1 µs → rad (ikkinchi komparator kanali yoki ADC orqali) |
| IR pult, avtomatik eshik | ~38 kHz modulyatsiya, paketlar | IPI < 0.1 ms → rad |
| Boshqa mashinalarning ADAS lidarlari (905 nm) | Juda yuqori yoki tasodifiy PRF, doimiy | Ma'lum "rad etish imzolari" ro'yxati + uzluksiz > 20 s signal → rad, ilovaga `NOISE` sifatida |
| Avtomobil tunda yo'l sensorlari | Davriy, past amplituda | Porog + paket qoidalari |

### 3.4 Imzolar jadvali
`signatures.json` (firmware ichida, OTA bilan yangilanadi):
```json
[ { "id": "unknown-generic", "ipi_us_min": 200, "ipi_us_max": 10000, "cv_max": 0.15, "min_pulses": 8 } ]
```
Sinov natijalari bilan aniq modellar qo'shiladi (`{"id":"model-x","ipi_us":[...]}`).

### 3.5 O'rganish rejimi
Ilovadagi yashirin menyu (Modul ekrani → versiyani 7 marta bosish): modul barcha paketlarni xom IPI ro'yxati bilan yuboradi, ilova ularni faylga yozadi va serverga `/v1/telemetry/laser-raw` (faqat admin qurilmalari) orqali yuklaydi. Shu tarzda haqiqiy o'lchagichlar imzolari yig'iladi.

## 4. BLE protokoli

- Qurilma nomi: `OGOH-L-XXXX` (XXXX = MAC oxirgi 2 bayti).
- Service UUID: Bosqich 9 boshida bitta tasodifiy 128-bit UUID yaratiladi va `docs/ble-uuids.md` ga yoziladi. Xarakteristikalar shu UUID ning 3–4 baytlarini o'zgartirib olinadi (`...0001`, `...0002`, ...).

| Xarakteristika | Xususiyat | Format |
|---|---|---|
| `EVENT` | notify | §4.1 |
| `STATUS` | read, notify (har 5 s) | §4.2 |
| `CONFIG` | read, write | §4.3 |
| `OTA_CTRL` / `OTA_DATA` | write / write-no-response | Bosqich 9 da |

Barcha ko'p baytli maydonlar little-endian.

### 4.1 EVENT (12 bayt)
| Bayt | Maydon | Tur | Izoh |
|---|---|---|---|
| 0 | `version` | u8 | `1` |
| 1 | `type` | u8 | `1=LASER, 2=RADAR(rev B), 3=NOISE, 4=TEST` |
| 2 | `sensor` | u8 | `0=old, 1=orqa` |
| 3 | `strength` | u8 | 0–255 (amplituda / porog) |
| 4–5 | `prf_hz` | u16 | |
| 6–7 | `pulses` | u16 | paketdagi impulslar |
| 8–11 | `uptime_ms` | u32 | |

### 4.2 STATUS (8 bayt)
`version u8, flags u8 (bit0 armed, bit1 learning), vin_mv u16, temp_c i8, threshold u8, fw_build u16`

### 4.3 CONFIG (4 bayt)
`sensitivity u8 (0/1/2), buzzer u8 (0/1), rear_enabled u8, reserved u8`

### 4.4 Ilova tomoni (`:hw:laser`)
- Avto qayta ulanish: oxirgi modul MAC saqlanadi, `DriveService` ishlayotganda har 10 s skanerlash (ulangan bo'lmasa).
- `EVENT` → `LaserEvent` → `AlertEngine.onExternalSignal()` (03, §6).
- Ulanish uzilsa: StatusStrip'da modul ikonkasi `text.tertiary`, ovozli xabar yo'q (faqat birinchi marta: "Laser modul uzildi").

## 5. Sinov rejasi
1. Stol sinovi: IR LED (940 nm) + signal generator bilan turli PRF lar → klassifikator to'g'riligi.
2. Shovqin sinovi: quyosh ostida, tunda fara yorug'ida, ADAS'li mashina orqasida 1 soat — soxta LASER = 0 bo'lishi kerak.
3. Dala sinovi: haqiqiy o'lchagich bilan (rasmiy ruxsat bilan, masalan, avtomaktab yoki sotuvchi orqali) — imzo yig'ish va masofa o'lchash.

## 6. Taxminiy tannarx (1 dona, Rev A)
| Qism | $ |
|---|---|
| ESP32-C3 modul | 2–3 |
| Fotodiodlar + optik filtr | 3–8 |
| Op-amp, komparator, monostabil | 3–6 |
| Quvvat qismi | 2–3 |
| PCB (JLCPCB kabi, 5 dona partiya) | 1–2 / dona |
| Korpus (3D bosma) | 1–3 |
| **Jami** | **~12–25** |
Narxlar taxminiy, buyurtma paytida tekshiriladi.
