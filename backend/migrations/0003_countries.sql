-- Country packs (docs/04-backend-api.md §3.2a): every camera belongs to one country's pack.

ALTER TABLE cameras
  ADD COLUMN country CHAR(2) NULL AFTER region,
  ADD KEY idx_country_status (country, status, version);

UPDATE cameras SET country = 'UZ';

-- One row per OSM import area (a country, or a tile of a large one).
CREATE TABLE osm_imports (
  area        VARCHAR(8) NOT NULL PRIMARY KEY,
  imported_at DATETIME NULL,
  failed_at   DATETIME NULL,
  objects     INT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
