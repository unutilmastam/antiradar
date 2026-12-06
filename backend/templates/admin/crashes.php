<?php
/** @var list<array{id: string, received_at: string, app: string, android: string, device: string, stack: string}> $rows */

use Ogoh\Admin\View;
?>
<main class="page">
  <h1>Xatolar</h1>
  <p class="muted">Ilovadan kelgan oxirgi 100 ta xato hisobot (ACRA), 30 kun saqlanadi.</p>
  <?php if ($rows === []) : ?>
    <p>Hisobot yo'q.</p>
  <?php endif; ?>
  <?php foreach ($rows as $r) : ?>
    <details class="crash">
      <summary>
        <?= View::e($r['received_at']) ?> · <?= View::e($r['app']) ?> · Android <?= View::e($r['android']) ?>
        · <?= View::e($r['device']) ?> — <span class="mono small"><?= View::e(strtok($r['stack'], "\n")) ?></span>
      </summary>
      <pre class="mono small"><?= View::e($r['stack']) ?></pre>
    </details>
  <?php endforeach; ?>
</main>
