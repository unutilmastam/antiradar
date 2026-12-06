<?php
/**
 * @var string $title
 * @var string $content
 * @var array{id: int, login: string, csrf: string}|null $admin
 * @var string $section
 */

use Ogoh\Admin\View;

$nav = ['map' => ['/admin', 'Xarita'], 'queue' => ['/admin/queue', "Ko'rib chiqish"],
    'devices' => ['/admin/devices', 'Qurilmalar'], 'stats' => ['/admin/stats', 'Statistika'],
    'crashes' => ['/admin/crashes', 'Xatolar'], 'audit' => ['/admin/audit', 'Audit']];
?>
<!doctype html>
<html lang="uz">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title><?= View::e($title) ?> — OGOH admin</title>
<link rel="stylesheet" href="/assets/admin/leaflet/leaflet.css">
<link rel="stylesheet" href="/assets/admin/admin.css">
</head>
<body<?= $admin !== null ? ' data-csrf="' . View::e($admin['csrf']) . '"' : '' ?>>
<?php if ($admin !== null) : ?>
<header class="top">
  <strong class="brand">OGOH</strong>
  <nav>
    <?php foreach ($nav as $key => [$href, $label]) : ?>
      <a href="<?= View::e($href) ?>"<?= $key === $section ? ' class="current" aria-current="page"' : '' ?>>
        <?= View::e($label) ?></a>
    <?php endforeach; ?>
  </nav>
  <form method="post" action="/admin/logout" class="logout">
    <input type="hidden" name="_csrf" value="<?= View::e($admin['csrf']) ?>">
    <span class="muted"><?= View::e($admin['login']) ?></span>
    <button type="submit" class="secondary">Chiqish</button>
  </form>
</header>
<?php endif; ?>
<?= $content ?>
</body>
</html>
