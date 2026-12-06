<?php
/** @var list<array<string, mixed>> $rows */

use Ogoh\Admin\View;
?>
<main class="page">
  <h1>Audit</h1>
  <table>
    <thead><tr><th>Vaqt (UTC)</th><th>Admin</th><th>Amal</th><th>Obyekt</th><th>Tafsilot</th></tr></thead>
    <tbody><?php foreach ($rows as $r) : ?>
      <tr><td><?= View::e($r['created_at']) ?></td><td><?= View::e($r['login']) ?></td><td><?= View::e($r['action']) ?></td>
        <td><?= View::e($r['target']) ?></td><td class="mono small"><?= View::e($r['payload']) ?></td></tr>
    <?php endforeach; ?></tbody>
  </table>
</main>
