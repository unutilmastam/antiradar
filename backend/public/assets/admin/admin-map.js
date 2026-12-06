/* OGOH admin maps. No inline script (CSP); data comes from data-* attributes and /admin/api/points. */
(function () {
  'use strict';
  var TILES = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
  var ATTRIBUTION = '&copy; OpenStreetMap';
  var LABELS = { ACTIVE: 'Faol', STALE: 'Eskirgan', CANDIDATE: 'Nomzod', LIVE: 'Jonli' };

  function color(name) {
    return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  }

  function base(el, lat, lng, zoom) {
    var map = L.map(el, { zoomControl: true }).setView([lat, lng], zoom);
    L.tileLayer(TILES, { maxZoom: 19, attribution: ATTRIBUTION }).addTo(map);
    return map;
  }

  function overview(el) {
    var saved = JSON.parse(localStorage.getItem('ogoh-admin-view') || 'null') || [41.311, 69.279, 12];
    var map = base(el, saved[0], saved[1], saved[2]);
    var colors = { ACTIVE: color('--state-ok'), STALE: color('--state-caution'),
      CANDIDATE: color('--text-secondary'), LIVE: color('--state-info') };
    var layers = {};
    Object.keys(LABELS).forEach(function (status) { layers[status] = L.layerGroup().addTo(map); });
    var note = document.getElementById('map-note');
    var request = 0;

    function load() {
      var b = map.getBounds();
      var c = map.getCenter();
      localStorage.setItem('ogoh-admin-view', JSON.stringify([c.lat, c.lng, map.getZoom()]));
      var bbox = [b.getSouth(), b.getWest(), b.getNorth(), b.getEast()].map(function (v) { return v.toFixed(5); });
      var mine = ++request;
      fetch(el.dataset.points + '?bbox=' + bbox.join(','), { credentials: 'same-origin' })
        .then(function (r) { return r.json(); })
        .then(function (data) {
          if (mine !== request) { return; }
          Object.keys(layers).forEach(function (s) { layers[s].clearLayers(); });
          note.hidden = !data.zoom_in;
          (data.points || []).forEach(function (p) {
            var status = p[5];
            var marker = L.circleMarker([p[2], p[3]], {
              radius: status === 'ACTIVE' ? 7 : 5, color: colors[status], weight: 2,
              fillOpacity: status === 'CANDIDATE' ? 0.2 : 0.8
            });
            var text = document.createElement('div');
            var title = document.createElement(status === 'LIVE' ? 'strong' : 'a');
            title.textContent = '#' + p[0] + ' ' + p[1];
            if (status !== 'LIVE') { title.href = '/admin/camera?id=' + p[0]; }
            text.appendChild(title);
            text.appendChild(document.createElement('br'));
            text.appendChild(document.createTextNode(LABELS[status] + ' · ' + p[6]));
            marker.bindPopup(text);
            layers[status].addLayer(marker);
          });
        });
    }

    document.querySelectorAll('[data-layer]').forEach(function (box) {
      box.addEventListener('change', function () {
        var layer = layers[box.dataset.layer];
        if (box.checked) { map.addLayer(layer); } else { map.removeLayer(layer); }
      });
    });
    map.on('moveend', load);
    load();
  }

  function bearing(from, to) {
    var rad = Math.PI / 180;
    var y = Math.sin((to.lng - from.lng) * rad) * Math.cos(to.lat * rad);
    var x = Math.cos(from.lat * rad) * Math.sin(to.lat * rad)
      - Math.sin(from.lat * rad) * Math.cos(to.lat * rad) * Math.cos((to.lng - from.lng) * rad);
    return Math.round((Math.atan2(y, x) / rad + 360) % 360);
  }

  function ahead(from, heading, metres) {
    var rad = Math.PI / 180;
    return L.latLng(from.lat + metres * Math.cos(heading * rad) / 111320,
      from.lng + metres * Math.sin(heading * rad) / (111320 * Math.cos(from.lat * rad)));
  }

  function camera(el) {
    var here = L.latLng(parseFloat(el.dataset.lat), parseFloat(el.dataset.lng));
    var map = base(el, here.lat, here.lng, 17);
    var input = document.getElementById('heading');
    L.circleMarker(here, { radius: 8, color: color('--fill-primary'), weight: 2, fillOpacity: 0.8 }).addTo(map);
    var arrow = L.polyline([], { color: color('--state-info'), weight: 4 }).addTo(map);

    function draw() {
      var h = parseInt(input.value, 10);
      arrow.setLatLngs(isNaN(h) ? [] : [here, ahead(here, h, 40)]);
    }
    map.on('click', function (e) { input.value = bearing(here, e.latlng); draw(); });
    input.addEventListener('input', draw);
    draw();
  }

  var overviewEl = document.getElementById('map');
  if (overviewEl) { overview(overviewEl); }
  var cameraEl = document.getElementById('camera-map');
  if (cameraEl) { camera(cameraEl); }
})();
