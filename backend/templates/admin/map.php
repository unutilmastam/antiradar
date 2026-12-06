<?php
/** Map page; points come from /admin/api/points (admin-map.js). */
?>
<main class="map-page">
  <div id="map" class="map" data-points="/admin/api/points"></div>
  <aside class="legend" aria-label="Qatlamlar">
    <label><input type="checkbox" data-layer="ACTIVE" checked> <span class="dot active"></span> Faol</label>
    <label><input type="checkbox" data-layer="STALE" checked> <span class="dot stale"></span> Eskirgan</label>
    <label><input type="checkbox" data-layer="CANDIDATE" checked> <span class="dot candidate"></span> Nomzod</label>
    <label><input type="checkbox" data-layer="LIVE" checked> <span class="dot live"></span> Jonli</label>
    <p class="muted" id="map-note" hidden>Kattaroq masshtabda ko'rsatiladi</p>
  </aside>
</main>
<script src="/assets/admin/leaflet/leaflet.js"></script>
<script src="/assets/admin/admin-map.js"></script>
