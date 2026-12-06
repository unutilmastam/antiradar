<?php
/**
 * @var string $login
 * @var string $secret
 * @var string $uri
 */

use Ogoh\Admin\View;

?>
<main class="narrow">
  <h1>Admin yaratildi</h1>
  <p>Login: <strong><?= View::e($login) ?></strong></p>
  <p>2FA kalitini autentifikator ilovasiga qo'lda kiriting (bu sahifa qayta ko'rsatilmaydi):</p>
  <p><code><?= View::e($secret) ?></code></p>
  <p><a href="<?= View::e($uri) ?>">Autentifikator ilovasida ochish</a></p>
  <p><a href="/admin/login">Kirish sahifasiga</a></p>
</main>
