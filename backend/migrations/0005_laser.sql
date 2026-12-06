-- Phase 9: laser module learning mode (docs/08-laser-module.md §3.5, 04 §3.7, 05).

ALTER TABLE devices ADD COLUMN lab TINYINT(1) NOT NULL DEFAULT 0 AFTER blocked;

CREATE TABLE laser_raw (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  client_id   CHAR(36) NOT NULL,
  device_id   CHAR(24) NOT NULL,
  sensor      TINYINT NOT NULL,
  captured_at DATETIME NOT NULL,
  pulses      SMALLINT NOT NULL,
  ipi_us      JSON NOT NULL,
  created_at  DATETIME NOT NULL,
  KEY idx_client (client_id),
  KEY idx_device (device_id, captured_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
