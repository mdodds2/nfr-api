CREATE TABLE organizations (
  id BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  name VARCHAR(100) NOT NULL,
  slug VARCHAR(50) UNIQUE NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME ON UPDATE CURRENT_TIMESTAMP
);

ALTER TABLE organizations
ADD COLUMN owner_user_id BINARY(16) NULL AFTER slug,
ADD CONSTRAINT u_organizations_owner UNIQUE (owner_user_id),
ADD CONSTRAINT fk_organizations_owner
FOREIGN KEY (owner_user_id) REFERENCES users(id);
