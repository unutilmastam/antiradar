<?php
/**
 * @var list<array<string, mixed>> $devices
 * @var bool $blocked
 * @var array{id: int, login: string, csrf: string} $admin
 */

use Ogoh\Admin\View;
?>
<main class="page">
  <h1>Qurilmalar</h1>
  <p><a href="/admin/devices<?= $blocked ? '' : '?blocked=1' ?>"><?= $blocked ? 'Hammasi' : 'Faqat bloklanganlar' ?></a></p>
  <table>
    <thead><tr><th>ID</th><th>Trust</th><th>Xabarlar</th><th>Ovozlar</th><th>Qurilma</th><th>Versiya</th>
      <th>Oxirgi faollik</th><th>Sinov qurilmasi</th><th></th></tr></thead>
    <tbody>
    <?php foreach ($devices as $d) : ?>
      <tr<?= (int) $d['blocked'] === 1 ? ' class="blocked"' : '' ?>>
        <td class="mono"><?= View::e($d['id']) ?></td>
        <td><?= View::e($d['trust']) ?></td>
        <td><?= View::e($d['reports']) ?></td>
        <td><?= View::e($d['votes']) ?></td>
        <td><?= View::e($d['platform']) ?> <?= View::e($d['model']) ?></td>
        <td><?= View::e($d['app_version']) ?></td>
        <td><?= View::e($d['last_seen_at']) ?></td>
        <td>
          <form method="post" action="/admin/devices">
            <input type="hidden" name="_csrf" value="<?= View::e($admin['csrf']) ?>">
            <input type="hidden" name="id" value="<?= View::e($d['id']) ?>">
            <input type="hidden" name="lab" value="<?= (int) $d['lab'] === 1 ? '0' : '1' ?>">
            <button type="submit" class="secondary"><?= (int) $d['lab'] === 1 ? 'Ha · o\'chirish' : "Yo'q · yoqish" ?></button>
          </form>
        </td>
        <td>
          <form method="post" action="/admin/devices">
            <input type="hidden" name="_csrf" value="<?= View::e($admin['csrf']) ?>">
            <input type="hidden" name="id" value="<?= View::e($d['id']) ?>">
            <?php if ((int) $d['blocked'] === 1) : ?>
              <input type="hidden" name="blocked" value="0"><button type="submit" class="secondary">Blokdan chiqarish</button>
            <?php else : ?>
              <input type="hidden" name="blocked" value="1"><button type="submit" class="danger">Bloklash</button>
            <?php endif; ?>
          </form>
        </td>
      </tr>
    <?php endforeach; ?>
    </tbody>
  </table>
</main>
