-- Phase 7: passive detection (docs/02-data-pipeline.md §5).

CREATE TABLE traffic_signals (
  osm_id     BIGINT NOT NULL PRIMARY KEY,
  lat        DECIMAL(9,6) NOT NULL,
  lng        DECIMAL(9,6) NOT NULL,
  cell       INT NOT NULL,
  KEY idx_cell (cell)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE telemetry_batches (
  client_id  CHAR(36) NOT NULL PRIMARY KEY,
  device_id  CHAR(24) NOT NULL,
  kind       VARCHAR(8) NOT NULL,
  accepted   INT NOT NULL,
  created_at DATETIME NOT NULL,
  KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE brake_events ADD KEY idx_hour (hour_ts);
