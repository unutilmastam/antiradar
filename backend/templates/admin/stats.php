<?php
/** @var array{active: list<array<string, mixed>>, age_days: float|null, activation_hours: float|null, no_share: float|null, jobs: list<array<string, mixed>>} $stats */

use Ogoh\Admin\View;

$dash = static fn (mixed $v, string $unit = ''): string => $v === null ? '—' : View::e($v) . $unit;
?>
<main class="page">
  <h1>Statistika</h1>
  <div class="cards">
    <div class="card"><span class="muted">Faol obyektlar</span>
      <strong><?= array_sum(array_map(static fn (array $r): int => (int) $r['n'], $stats['active'])) ?></strong></div>
    <div class="card"><span class="muted">O'rtacha yosh (oxirgi tasdiq)</span>
      <strong><?= $dash($stats['age_days'], ' kun') ?></strong></div>
    <div class="card"><span class="muted">Nomzoddan faolgacha (mediana, 90 kun)</span>
      <strong><?= $dash($stats['activation_hours'], ' soat') ?></strong></div>
    <div class="card"><span class="muted">Faol obyektlarga "Yo'q" ulushi (30 kun)</span>
      <strong><?= $stats['no_share'] === null ? '—' : View::e(round($stats['no_share'] * 100, 1)) . ' %' ?></strong></div>
  </div>
  <h2>Mamlakatlar bo'yicha faol obyektlar</h2>
  <table>
    <thead><tr><th>Mamlakat</th><th>Soni</th></tr></thead>
    <tbody><?php foreach ($stats['active'] as $r) : ?>
      <tr><td><?= View::e($r['country']) ?></td><td><?= View::e($r['n']) ?></td></tr>
    <?php endforeach; ?></tbody>
  </table>
  <h2>Cron ishlari</h2>
  <table>
    <thead><tr><th>Ish</th><th>Oxirgi ishga tushish</th><th>Oxirgi muvaffaqiyat</th></tr></thead>
    <tbody><?php foreach ($stats['jobs'] as $j) : ?>
      <tr<?= $j['last_ok_at'] !== $j['last_run_at'] ? ' class="blocked"' : '' ?>>
        <td><?= View::e($j['job']) ?></td><td><?= View::e($j['last_run_at']) ?></td><td><?= View::e($j['last_ok_at']) ?></td></tr>
    <?php endforeach; ?></tbody>
  </table>
</main>
