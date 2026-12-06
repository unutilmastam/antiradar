<?php
/** @var array{conflicts: list<array<string, mixed>>, passive: list<array<string, mixed>>, waiting: list<array<string, mixed>>} $queue */

use Ogoh\Admin\View;

$sections = [
    'conflicts' => ["Ziddiyatli ovozlar (30 kunda ≥ 3 Ha va ≥ 3 Yo'q)", ['yes' => 'Ha', 'no' => "Yo'q"]],
    'passive' => ['Passiv nomzodlar', ['limit_guess' => 'Chegara (taxmin)', 'created_at' => 'Paydo bo\'ldi']],
    'waiting' => ['14 kundan beri nomzod', ['created_at' => "Paydo bo'ldi"]],
];
?>
<main class="page">
  <h1>Ko'rib chiqish kerak</h1>
  <?php foreach ($sections as $key => [$heading, $extra]) : ?>
    <section>
      <h2><?= View::e($heading) ?> <span class="muted">(<?= count($queue[$key]) ?>)</span></h2>
      <?php if ($queue[$key] === []) : ?>
        <p class="muted">Bo'sh</p>
      <?php else : ?>
        <table>
          <thead><tr><th>ID</th><th>Tur</th><th>Ishonch</th>
            <?php foreach ($extra as $label) : ?><th><?= View::e($label) ?></th><?php endforeach; ?></tr></thead>
          <tbody>
          <?php foreach ($queue[$key] as $row) : ?>
            <tr>
              <td><a href="/admin/camera?id=<?= View::e($row['id']) ?>"><?= View::e($row['id']) ?></a></td>
              <td><?= View::e($row['type']) ?></td>
              <td><?= View::e($row['confidence']) ?></td>
              <?php foreach (array_keys($extra) as $column) : ?><td><?= View::e($row[$column]) ?></td><?php endforeach; ?>
            </tr>
          <?php endforeach; ?>
          </tbody>
        </table>
      <?php endif; ?>
    </section>
  <?php endforeach; ?>
</main>
