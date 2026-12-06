# 05 — Ma'lumotlar bazasi

## 1. Server (MySQL 8 / MariaDB 10.6+, `utf8mb4`, InnoDB)

Koordinatalar `DECIMAL(9,6)` (≈ 0.11 m aniqlik). Qidiruv uchun `cell` ustuni: `FLOOR(lat*100)*100000 + FLOOR(lng*100)` (mijozdagi indeks bilan bir xil to'r).

```sql
CREATE TABLE devices (
  id            CHAR(24) PRIMARY KEY,           -- d_ + base32
  install_id    CHAR(36) NOT NULL UNIQUE,
  secret_enc    VARBINARY(128) NOT NULL,        -- device_secret, APP_KEY bilan AES-256-GCM shifrlangan
  trust         DECIMAL(4,3) NOT NULL DEFAULT 0.500,
  platform      VARCHAR(16) NOT NULL,
  os_version    SMALLINT,
  model         VARCHAR(64),
  head_unit     TINYINT(1) NOT NULL DEFAULT 0,
  app_version   VARCHAR(16),
  blocked       TINYINT(1) NOT NULL DEFAULT 0,
  lab           TINYINT(1) NOT NULL DEFAULT 0,   -- laser imzolarini yig'uvchi sinov qurilmasi (9-bosqich)
  created_at    DATETIME NOT NULL,
  last_seen_at  DATETIME NOT NULL
);

CREATE TABLE cameras (
  id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  type          ENUM('SPEED_FIXED','AVG_START','AVG_END','RED_LIGHT','LANE','STOP_LINE','POLICE_POST','DUMMY') NOT NULL,
  lat           DECIMAL(9,6) NOT NULL,
  lng           DECIMAL(9,6) NOT NULL,
  cell          INT NOT NULL,
  heading       SMALLINT NULL,                  -- 0..359, NULL = ikki tomon
  speed_limit   SMALLINT NULL,
  limit_guess   SMALLINT NULL,                  -- passiv taxmin
  confidence    DECIMAL(4,3) NOT NULL,
  status        ENUM('CANDIDATE','ACTIVE','STALE','REMOVED','REJECTED') NOT NULL,
  flags         SMALLINT UNSIGNED NOT NULL DEFAULT 0,  -- 1 hotspot, 2 osm, 4 locked, 8 passive
  osm_id        BIGINT NULL UNIQUE,
  region        VARCHAR(32) NULL,               -- viloyat kodi (statistika)
  country       CHAR(2) NULL,                   -- paket (04 §3.2a); NULL = hech bir paketda emas
  osm_area      VARCHAR(8) NULL,                -- qaysi OSM import hududidan kelgan (02 §3)
  version       INT UNSIGNED NOT NULL,          -- oxirgi o'zgargan global versiya
  last_positive_at DATETIME NULL,
  created_at    DATETIME NOT NULL,
  updated_at    DATETIME NOT NULL,
  KEY idx_cell (cell),
  KEY idx_status_version (status, version)
);

CREATE TABLE avg_sections (
  id         INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  start_id   INT UNSIGNED NOT NULL,
  end_id     INT UNSIGNED NOT NULL,
  length_m   INT UNSIGNED NOT NULL,
  speed_limit SMALLINT NOT NULL,
  version    INT UNSIGNED NOT NULL,
  FOREIGN KEY (start_id) REFERENCES cameras(id),
  FOREIGN KEY (end_id)   REFERENCES cameras(id)
);

CREATE TABLE live_events (
  id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  type          ENUM('MOBILE_RADAR','POLICE_POST') NOT NULL,
  lat           DECIMAL(9,6) NOT NULL,
  lng           DECIMAL(9,6) NOT NULL,
  cell          INT NOT NULL,
  heading       SMALLINT NULL,
  confirmations SMALLINT NOT NULL DEFAULT 1,
  denials       SMALLINT NOT NULL DEFAULT 0,
  source        ENUM('button','laser') NOT NULL,
  created_by    CHAR(24) NOT NULL,
  created_at    DATETIME NOT NULL,
  expires_at    DATETIME NOT NULL,
  KEY idx_cell_exp (cell, expires_at)
);

CREATE TABLE reports (                          -- har bir xom xabar (audit va trust uchun)
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  client_id   CHAR(36) NOT NULL UNIQUE,
  device_id   CHAR(24) NOT NULL,
  type        VARCHAR(16) NOT NULL,
  lat         DECIMAL(9,6) NOT NULL,
  lng         DECIMAL(9,6) NOT NULL,
  heading     SMALLINT NULL,
  speed_kmh   SMALLINT NULL,
  accuracy    SMALLINT NULL,
  source      VARCHAR(8) NOT NULL,
  target_kind ENUM('camera','live') NULL,
  target_id   INT UNSIGNED NULL,
  outcome     ENUM('pending','merged','created','ignored') NOT NULL DEFAULT 'pending',
  created_at  DATETIME NOT NULL,
  KEY idx_device_time (device_id, created_at)
);

CREATE TABLE votes (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  client_id   CHAR(36) NOT NULL UNIQUE,
  device_id   CHAR(24) NOT NULL,
  target_kind ENUM('camera','live') NOT NULL,
  target_id   INT UNSIGNED NOT NULL,
  value       TINYINT NOT NULL,               -- 1 / -1
  weight      DECIMAL(4,3) NOT NULL,          -- trust ovoz berilgan paytdagi
  applied     TINYINT(1) NOT NULL DEFAULT 0,
  vote_day    DATE NOT NULL,                  -- MariaDB funksional indeksni qo'llamaydi, shuning uchun alohida ustun
  created_at  DATETIME NOT NULL,
  UNIQUE KEY uq_device_target_day (device_id, target_kind, target_id, vote_day)
);

CREATE TABLE confidence_log (                   -- har o'zgarish: admin "nega" deb ko'ra olishi uchun
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  camera_id   INT UNSIGNED NOT NULL,
  delta       DECIMAL(5,3) NOT NULL,
  reason      VARCHAR(32) NOT NULL,           -- report, vote_yes, vote_no, osm, cluster, laser, decay, admin
  ref_id      BIGINT NULL,
  created_at  DATETIME NOT NULL,
  KEY idx_camera (camera_id, created_at)
);

CREATE TABLE brake_events (
  id         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  device_id  CHAR(24) NOT NULL,
  lat        DECIMAL(9,6) NOT NULL,
  lng        DECIMAL(9,6) NOT NULL,
  cell       INT NOT NULL,
  heading    SMALLINT NOT NULL,
  v0         SMALLINT NOT NULL,
  vmin       SMALLINT NOT NULL,
  v1         SMALLINT NOT NULL,
  accuracy   SMALLINT NOT NULL,
  hour_ts    DATETIME NOT NULL,
  created_at DATETIME NOT NULL,
  KEY idx_cell_time (cell, hour_ts)
);

CREATE TABLE pass_counts (
  geohash7   CHAR(7) NOT NULL,
  hbucket    TINYINT NOT NULL,
  day        DATE NOT NULL,
  passes     INT UNSIGNED NOT NULL,
  devices    INT UNSIGNED NOT NULL,
  PRIMARY KEY (geohash7, hbucket, day)
);

CREATE TABLE candidates_passive (               -- klaster natijasi (oraliq)
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  lat         DECIMAL(9,6) NOT NULL,
  lng         DECIMAL(9,6) NOT NULL,
  heading     SMALLINT NOT NULL,
  n_devices   INT NOT NULL,
  n_days      INT NOT NULL,
  ratio       DECIMAL(4,3) NOT NULL,
  radius_m    SMALLINT NOT NULL,
  limit_guess SMALLINT NULL,
  camera_id   INT UNSIGNED NULL,             -- cameras ga bog'langan bo'lsa
  updated_at  DATETIME NOT NULL
);

CREATE TABLE meta (k VARCHAR(32) PRIMARY KEY, v VARCHAR(255) NOT NULL);  -- global_version va h.k.
CREATE TABLE rate_limits (device_id CHAR(24), bucket VARCHAR(16), window_start DATETIME, count INT,
                          PRIMARY KEY (device_id, bucket, window_start));
CREATE TABLE job_state (job VARCHAR(32) PRIMARY KEY, cursor_val VARCHAR(64), last_run_at DATETIME, last_ok_at DATETIME);
CREATE TABLE admin_users (id INT AUTO_INCREMENT PRIMARY KEY, login VARCHAR(32) UNIQUE, pass_hash VARCHAR(255),
                          totp_secret VARCHAR(64), created_at DATETIME);
CREATE TABLE audit_log (id BIGINT AUTO_INCREMENT PRIMARY KEY, admin_id INT, action VARCHAR(32),
                        target VARCHAR(32), payload JSON, created_at DATETIME);
```

> HMAC tekshirish uchun serverga secret'ning o'zi kerak, shuning uchun u xesh emas, `APP_KEY` (`.env`) bilan shifrlangan holda saqlanadi.

### Versiyalash
`meta.global_version` bitta tranzaksiyada `SELECT ... FOR UPDATE` bilan oshiriladi. O'chirilgan obyektlar `cameras` da `status IN ('REMOVED','REJECTED')` bilan qoladi → delta'da `deletes` ga tushadi.

### Admin sessiyalari va faollashuv vaqti (8-bosqich)
```sql
CREATE TABLE admin_sessions (
  token_hash CHAR(64) NOT NULL PRIMARY KEY,   -- SHA-256(cookie token); tokenning o'zi saqlanmaydi
  admin_id   INT NOT NULL,
  csrf       CHAR(32) NOT NULL,
  created_at DATETIME NOT NULL,
  expires_at DATETIME NOT NULL
);
ALTER TABLE cameras ADD COLUMN activated_at DATETIME NULL;  -- CANDIDATE → ACTIVE vaqti (02 §9 median)
```

### OSM import hududlari
```sql
CREATE TABLE osm_imports (           -- 02 §3: bitta ishda bitta hudud
  area        VARCHAR(8) NOT NULL PRIMARY KEY,   -- 'UZ', 'RU-3', ...
  imported_at DATETIME NULL,
  failed_at   DATETIME NULL,
  objects     INT NOT NULL DEFAULT 0
);
```

### Laser o'rganish yozuvlari (9-bosqich)
```sql
CREATE TABLE laser_raw (             -- 08 §3.5: faqat devices.lab = 1 qurilmalardan
  id         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  client_id  CHAR(36) NOT NULL,      -- to'plam idempotentligi
  device_id  CHAR(24) NOT NULL,
  sensor     TINYINT NOT NULL,
  captured_at DATETIME NOT NULL,
  pulses     SMALLINT NOT NULL,
  ipi_us     JSON NOT NULL,           -- [1002, 998, ...]
  created_at DATETIME NOT NULL,
  KEY idx_client (client_id),
  KEY idx_device (device_id, captured_at)
);
```

## 2. Mijoz (Room)

```kotlin
@Entity(tableName = "cameras", indices = [Index("cell")])
data class CameraEntity(
  @PrimaryKey val id: Int,
  val type: String,
  val lat: Double,
  val lng: Double,
  val cell: Long,
  val heading: Int?,
  val speedLimit: Int?,
  val confidence: Float,
  val status: Char,          // 'A' | 'S'
  val flags: Int,
  val country: String,       // paket kodi
)

@Entity(tableName = "region_packs")       // o'rnatilgan mamlakat paketlari (04 §3.2a)
data class RegionPackEntity(@PrimaryKey val code: String, val version: Long?, val etag: String?,
                            val cameras: Int, val syncedAt: Long?)

@Entity(tableName = "avg_sections")
data class AvgSectionEntity(@PrimaryKey val id: Int, val startId: Int, val endId: Int,
                            val lengthM: Int, val speedLimit: Int, val country: String)

@Entity(tableName = "live_events")
data class LiveEventEntity(@PrimaryKey val id: Int, val type: String, val lat: Double, val lng: Double,
                           val heading: Int?, val confirmations: Int, val expiresAt: Long)

@Entity(tableName = "outbox")              // yuborilmagan xabar/ovoz/telemetriya
data class OutboxEntity(@PrimaryKey val clientId: String, val kind: String, // report|vote|brake|passes
                        val payloadJson: String, val createdAt: Long, val attempts: Int = 0)

@Entity(tableName = "sync_state")
data class SyncStateEntity(@PrimaryKey val key: String, val value: String)  // version, etag, last_sync
```

- Versiya va ETag har paket uchun `region_packs` da (v3 dan; v2 dagi `sync_state` qiymatlari `UZ` paketiga ko'chiriladi).
- Snapshot qo'llash (paket bo'yicha): bitta tranzaksiyada shu mamlakatning `DELETE` + bulk `INSERT` (10 000 qator ≈ 300 ms), keyin `CameraIndex` qayta quriladi.
- `outbox`: WorkManager `NetworkType.CONNECTED`, eksponensial qayta urinish (30 s → 6 soat), 7 kundan eski yozuvlar o'chiriladi.
- Jonli voqealar Room'da faqat offline holat uchun keshlanadi (eskirganlari ilova ishga tushganda tozalanadi).
