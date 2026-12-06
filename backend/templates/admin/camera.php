<?php
/**
 * @var array<string, mixed> $camera
 * @var list<string> $types
 * @var string|null $notice
 * @var array{id: int, login: string, csrf: string} $admin
 */

use Ogoh\Admin\ConfidenceChart;
use Ogoh\Admin\View;
use Ogoh\Job\ScoreJob;

$id = (int) $camera['id'];
$locked = ((int) $camera['flags'] & 4) === 4;
/** @var list<array<string, mixed>> $log */
$log = $camera['log'];
$series = ConfidenceChart::series((float) $camera['confidence'], $log);
$done = ['confirm' => 'tasdiqlandi', 'reject' => 'rad etildi', 'edit' => 'saqlandi', 'lock' => 'qulflandi',
    'unlock' => 'qulf ochildi', 'merge' => 'birlashtirildi'];
$csrf = '<input type="hidden" name="_csrf" value="' . View::e($admin['csrf']) . '">';
$flags = array_filter([1 => 'hotspot', 2 => 'OSM', 4 => 'qulflangan', 8 => 'passiv'],
    static fn (int $bit): bool => ((int) $camera['flags'] & $bit) === $bit, ARRAY_FILTER_USE_KEY);
$facts = [
    'Holat' => $camera['status'], 'Ishonch' => $camera['confidence'], 'Mamlakat' => $camera['country'],
    'Koordinata' => $camera['lat'] . ', ' . $camera['lng'], 'Chegara' => $camera['speed_limit'],
    'Chegara (taxmin)' => $camera['limit_guess'], 'Yo\'nalish' => $camera['heading'],
    'Bayroqlar' => implode(', ', $flags), 'OSM' => $camera['osm_id'], 'Versiya' => $camera['version'],
    "Paydo bo'ldi" => $camera['created_at'], 'Faollashdi' => $camera['activated_at'],
    'Oxirgi tasdiq' => $camera['last_positive_at'],
];
$tables = [
    'Ovozlar' => [$camera['votes'], ['created_at' => 'Vaqt', 'device_id' => 'Qurilma', 'value' => 'Ovoz', 'weight' => "Og'irlik"]],
    'Xabarlar' => [$camera['reports'], ['created_at' => 'Vaqt', 'device_id' => 'Qurilma', 'type' => 'Tur', 'source' => 'Manba',
        'outcome' => 'Natija']],
    'Signallar tarixi' => [$log, ['created_at' => 'Vaqt', 'reason' => 'Sabab', 'delta' => "O'zgarish", 'ref_id' => 'Manba']],
];
?>
<main class="page">
  <h1>Kamera <?= $id ?> <span class="muted"><?= View::e($camera['type']) ?></span></h1>
  <?php if ($notice !== null) : ?><p class="ok" role="status">Kamera <?= View::e($done[$notice] ?? $notice) ?></p><?php endif; ?>
  <div class="split">
    <dl class="facts">
      <?php foreach ($facts as $label => $value) : ?>
        <dt><?= View::e($label) ?></dt><dd><?= View::e($value ?? '—') ?></dd>
      <?php endforeach; ?>
    </dl>
    <div id="camera-map" class="map small" data-lat="<?= View::e($camera['lat']) ?>"
      data-lng="<?= View::e($camera['lng']) ?>" data-heading="<?= View::e($camera['heading']) ?>"></div>
  </div>

  <section class="actions">
    <form method="post" action="/admin/camera?id=<?= $id ?>"><?= $csrf ?>
      <button name="action" value="confirm">Tasdiqlash</button>
      <button name="action" value="reject" class="danger">Rad etish</button>
      <button name="action" value="<?= $locked ? 'unlock' : 'lock' ?>" class="secondary">
        <?= $locked ? 'Qulfni ochish' : 'Qulflash' ?></button>
    </form>
    <form method="post" action="/admin/camera?id=<?= $id ?>" class="row"><?= $csrf ?>
      <input type="hidden" name="action" value="edit">
      <label>Tur <select name="type">
        <?php foreach ($types as $type) : ?>
          <option<?= $type === $camera['type'] ? ' selected' : '' ?>><?= View::e($type) ?></option>
        <?php endforeach; ?></select></label>
      <label>Chegara <input name="speed_limit" inputmode="numeric" size="4" value="<?= View::e($camera['speed_limit']) ?>"></label>
      <label>Yo'nalish <input id="heading" name="heading" inputmode="numeric" size="4"
        value="<?= View::e($camera['heading']) ?>"></label>
      <button type="submit">Saqlash</button>
    </form>
    <p class="muted small">Yo'nalish: xaritada kamera qaragan tomonni bosing.</p>
    <?php if ($camera['nearby'] !== []) : ?>
      <form method="post" action="/admin/camera?id=<?= $id ?>" class="row"><?= $csrf ?>
        <input type="hidden" name="action" value="merge">
        <label>Shu nuqtaga birlashtirish <select name="other">
          <?php foreach ($camera['nearby'] as $n) : ?>
            <option value="<?= View::e($n['id']) ?>"><?= View::e($n['id'] . ' · ' . $n['type'] . ' · ' . $n['status']
                . ' · ' . $n['confidence']) ?></option>
          <?php endforeach; ?></select></label>
        <button type="submit" class="secondary">Birlashtirish</button>
      </form>
    <?php endif; ?>
  </section>

  <h2>Ishonch</h2>
  <svg class="chart" viewBox="0 0 <?= ConfidenceChart::WIDTH ?> <?= ConfidenceChart::HEIGHT ?>"
    preserveAspectRatio="none" role="img" aria-label="Ishonch tarixi">
    <line class="threshold" x1="0" x2="<?= ConfidenceChart::WIDTH ?>"
      y1="<?= ConfidenceChart::HEIGHT * (1 - ScoreJob::ACTIVATE_AT) ?>" y2="<?= ConfidenceChart::HEIGHT * (1 - ScoreJob::ACTIVATE_AT) ?>"></line>
    <polyline points="<?= View::e(ConfidenceChart::points($series)) ?>"></polyline>
  </svg>

  <?php foreach ($tables as $heading => [$rows, $columns]) : ?>
    <h2><?= View::e($heading) ?> <span class="muted">(<?= count($rows) ?>)</span></h2>
    <?php if ($rows !== []) : ?>
      <table>
        <thead><tr><?php foreach ($columns as $label) : ?><th><?= View::e($label) ?></th><?php endforeach; ?></tr></thead>
        <tbody><?php foreach ($rows as $row) : ?>
          <tr><?php foreach (array_keys($columns) as $c) : ?><td><?= View::e($row[$c]) ?></td><?php endforeach; ?></tr>
        <?php endforeach; ?></tbody>
      </table>
    <?php endif; ?>
  <?php endforeach; ?>
</main>
<script src="/assets/admin/leaflet/leaflet.js"></script>
<script src="/assets/admin/admin-map.js"></script>
