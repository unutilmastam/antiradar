-- Phase 8: admin panel (docs/04-backend-api.md §5, 05 "Admin sessiyalari").

CREATE TABLE admin_sessions (
  token_hash CHAR(64) NOT NULL PRIMARY KEY,
  admin_id   INT NOT NULL,
  csrf       CHAR(32) NOT NULL,
  created_at DATETIME NOT NULL,
  expires_at DATETIME NOT NULL,
  KEY idx_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE cameras ADD COLUMN activated_at DATETIME NULL AFTER last_positive_at;

ALTER TABLE audit_log ADD KEY idx_created (created_at);
