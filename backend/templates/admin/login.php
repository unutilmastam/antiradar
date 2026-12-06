<?php
/** @var string|null $error */

use Ogoh\Admin\View;

$messages = ['wrong' => "Login, parol yoki kod noto'g'ri", 'limit' => "Urinishlar ko'p. 15 daqiqadan keyin qayta urinib ko'ring"];
?>
<main class="narrow">
  <h1>OGOH admin</h1>
  <?php if ($error !== null) : ?>
    <p class="alert" role="alert"><?= View::e($messages[$error] ?? $error) ?></p>
  <?php endif; ?>
  <form method="post" action="/admin/login" class="stack">
    <label>Login <input name="login" autocomplete="username" required autofocus></label>
    <label>Parol <input name="password" type="password" autocomplete="current-password" required></label>
    <label>Kod (2FA) <input name="code" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9 ]{6,7}" required></label>
    <button type="submit">Kirish</button>
  </form>
</main>
