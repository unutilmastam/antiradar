# Dala sinovlari

Bosqich 11 qabul mezoni: **3 xil magnitolada 1 haftalik** real sinov, har biri shu papkada hisobot bilan. Tartib — 11-hujjat §5.

## Har haydash
1. Sozlamalar → **Sinov jurnali** yoqilgan bo'lsin.
2. Marshrut: shahar + magistral, ≥ 50 km. Yo'ldagi ma'lum kameralar oldindan admin panelda tekshirilgan bo'lsin.
3. Haydash davomida qo'lda faqat g'ayrioddiy holatni eslab qoling (soxta ogohlantirish, o'tkazib yuborilgan kamera, kech ogohlantirish) — vaqti bilan.
4. Haydashdan keyin: Sozlamalar → **Jurnalni ulashish** → Telegram. Faylni va eslatmalarni Claude Code sessiyasiga yuboring: u `YYYY-MM-DD-marshrut.md` hisobotini shu shablon bo'yicha yozadi.

## Jurnal formati (`files/fieldlog/*.csv`)
`time_ms,kind,lat,lng,speed_kmh,accuracy_m,camera_id,detail`
- `fix` / `predicted` — GPS nuqtasi, sekundiga 1 ta (`predicted` — tunnelda taxminiy).
- `started`, `joined`, `near`, `over`, `over_beep`, `passed`, `cancelled`, `average_started`, `average_over`, `average_ended` — ogohlantirish hodisalari (03-hujjat), `detail` da turi, chegara, masofa.
- `vote` — "Ha"/"Yo'q" javobi: `detail` = `camera yes`, `live no` va h.k.

## Hisobot shabloni
```markdown
# YYYY-MM-DD — <marshrut>
- Qurilma: <brend, model, Android>  (docs/head-units.md qatori)
- Ilova versiyasi: 1.0.N
- Masofa: N km, vaqt: N soat, ob-havo/tunnel: ...

## Metrikalar (11-hujjat §4)
| Metrika | Natija | Maqsad |
|---|---|---|
| Soxta ogohlantirish | N (N / 100 km) | < 1 / 100 km |
| O'tkazib yuborilgan ACTIVE kamera | N / N | < 1% |
| Oldindan vaqt (≤ 100 km/soat) | min N s, median N s | ≥ 15 s |
| Batareya (telefon bo'lsa) | N% / soat | ≤ 4% / soat |

## Topilgan xatolar
- <tavsif> → simulyatsiya stsenariysi S__ (tools/routes/...)

## Xulosa
```
