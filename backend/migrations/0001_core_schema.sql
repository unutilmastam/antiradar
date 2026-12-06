-- Core schema from docs/05-database.md §1. MySQL 8 / MariaDB 10.6+, utf8mb4, InnoDB.

CREATE TABLE devices (
  id            CHAR(24) NOT NULL PRIMARY KEY,
  install_id    CHAR(36) NOT NULL UNIQUE,
  secret_enc    VARBINARY(128) NOT NULL,
  trust         DECIMAL(4,3) NOT NULL DEFAULT 0.500,
  platform      VARCHAR(16) NOT NULL,
  os_version    SMALLINT NULL,
  model         VARCHAR(64) NULL,
  head_unit     TINYINT(1) NOT NULL DEFAULT 0,
  app_version   VARCHAR(16) NULL,
  blocked       TINYINT(1) NOT NULL DEFAULT 0,
  created_at    DATETIME NOT NULL,
  last_seen_at  DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE cameras (
  id            INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  type          ENUM('SPEED_FIXED','AVG_START','AVG_END','RED_LIGHT','LANE','STOP_LINE','POLICE_POST','DUMMY') NOT NULL,
  lat           DECIMAL(9,6) NOT NULL,
  lng           DECIMAL(9,6) NOT NULL,
  cell          INT NOT NULL,
  heading       SMALLINT NULL,
  speed_limit   SMALLINT NULL,
  limit_guess   SMALLINT NULL,
  confidence    DECIMAL(4,3) NOT NULL,
  status        ENUM('CANDIDATE','ACTIVE','STALE','REMOVED','REJECTED') NOT NULL,
  flags         SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  osm_id        BIGINT NULL UNIQUE,
  region        VARCHAR(32) NULL,
  version       INT UNSIGNED NOT NULL,
  last_positive_at DATETIME NULL,
  created_at    DATETIME NOT NULL,
  updated_at    DATETIME NOT NULL,
  KEY idx_cell (cell),
  KEY idx_status_version (status, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE avg_sections (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  start_id    INT UNSIGNED NOT NULL,
  end_id      INT UNSIGNED NOT NULL,
  length_m    INT UNSIGNED NOT NULL,
  speed_limit SMALLINT NOT NULL,
  version     INT UNSIGNED NOT NULL,
  UNIQUE KEY uq_start_end (start_id, end_id),
  CONSTRAINT fk_avg_start FOREIGN KEY (start_id) REFERENCES cameras(id),
  CONSTRAINT fk_avg_end FOREIGN KEY (end_id) REFERENCES cameras(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reports (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE votes (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  client_id   CHAR(36) NOT NULL UNIQUE,
  device_id   CHAR(24) NOT NULL,
  target_kind ENUM('camera','live') NOT NULL,
  target_id   INT UNSIGNED NOT NULL,
  value       TINYINT NOT NULL,
  weight      DECIMAL(4,3) NOT NULL,
  applied     TINYINT(1) NOT NULL DEFAULT 0,
  vote_day    DATE NOT NULL,
  created_at  DATETIME NOT NULL,
  UNIQUE KEY uq_device_target_day (device_id, target_kind, target_id, vote_day)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE confidence_log (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  camera_id   INT UNSIGNED NOT NULL,
  delta       DECIMAL(5,3) NOT NULL,
  reason      VARCHAR(32) NOT NULL,
  ref_id      BIGINT NULL,
  created_at  DATETIME NOT NULL,
  KEY idx_camera (camera_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE pass_counts (
  geohash7   CHAR(7) NOT NULL,
  hbucket    TINYINT NOT NULL,
  day        DATE NOT NULL,
  passes     INT UNSIGNED NOT NULL,
  devices    INT UNSIGNED NOT NULL,
  PRIMARY KEY (geohash7, hbucket, day)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE candidates_passive (
  id          INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  lat         DECIMAL(9,6) NOT NULL,
  lng         DECIMAL(9,6) NOT NULL,
  heading     SMALLINT NOT NULL,
  n_devices   INT NOT NULL,
  n_days      INT NOT NULL,
  ratio       DECIMAL(4,3) NOT NULL,
  radius_m    SMALLINT NOT NULL,
  limit_guess SMALLINT NULL,
  camera_id   INT UNSIGNED NULL,
  updated_at  DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE meta (
  k VARCHAR(32) NOT NULL PRIMARY KEY,
  v VARCHAR(255) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO meta (k, v) VALUES ('global_version', '0');

CREATE TABLE rate_limits (
  device_id    CHAR(24) NOT NULL,
  bucket       VARCHAR(16) NOT NULL,
  window_start DATETIME NOT NULL,
  count        INT NOT NULL,
  PRIMARY KEY (device_id, bucket, window_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE job_state (
  job         VARCHAR(32) NOT NULL PRIMARY KEY,
  cursor_val  VARCHAR(64) NULL,
  last_run_at DATETIME NULL,
  last_ok_at  DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE admin_users (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  login       VARCHAR(32) NOT NULL UNIQUE,
  pass_hash   VARCHAR(255) NOT NULL,
  totp_secret VARCHAR(64) NULL,
  created_at  DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_log (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  admin_id   INT NULL,
  action     VARCHAR(32) NOT NULL,
  target     VARCHAR(32) NULL,
  payload    JSON NULL,
  created_at DATETIME NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
