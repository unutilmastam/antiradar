<?php
/** @var string|null $error */

use Ogoh\Admin\View;

$messages = [
    'code' => "Kod noto'g'ri",
    'limit' => "Urinishlar ko'p. 15 daqiqadan keyin qayta urinib ko'ring",
];
?>
<main class="narrow">
  <h1>Birinchi admin</h1>
  <p class="muted">Kod cPanel File Manager'da: <code>ogoh/backend/storage/admin-setup.txt</code></p>
  <?php if ($error !== null) : ?>
    <p class="alert" role="alert"><?= View::e($messages[$error] ?? $error) ?></p>
  <?php endif; ?>
  <form method="post" action="/admin/setup" class="stack">
    <label>Kod <input name="code" autocomplete="off" required autofocus></label>
    <label>Login <input name="login" autocomplete="username" pattern="[a-z0-9_.\-]{3,32}" required></label>
    <label>Parol (kamida 12 belgi)
      <input name="password" type="password" autocomplete="new-password" minlength="12" required></label>
    <button type="submit">Yaratish</button>
  </form>
</main>
