CREATE TABLE users (
  id VARCHAR(36) PRIMARY KEY,
  username VARCHAR(40) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  display_name VARCHAR(80) NOT NULL,
  email VARCHAR(254) NOT NULL,
  phone VARCHAR(30) NOT NULL DEFAULT '',
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL,
  last_login_at TIMESTAMP(6) NULL
);
CREATE TABLE posts (
  id VARCHAR(36) PRIMARY KEY,
  author_id VARCHAR(36) NOT NULL,
  title VARCHAR(1000) NOT NULL,
  content TEXT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  views BIGINT NOT NULL DEFAULT 0,
  FOREIGN KEY (author_id) REFERENCES users(id)
);
CREATE INDEX posts_created ON posts(created_at, id);
CREATE INDEX posts_author ON posts(author_id);
CREATE TABLE attachments (
  id VARCHAR(36) PRIMARY KEY,
  uploader_id VARCHAR(36) NOT NULL,
  post_id VARCHAR(36) NULL,
  object_key VARCHAR(200) NOT NULL UNIQUE,
  original_name VARCHAR(200) NOT NULL,
  content_type VARCHAR(100) NOT NULL,
  size_bytes BIGINT NOT NULL,
  state VARCHAR(20) NOT NULL DEFAULT 'UPLOADING',
  created_at TIMESTAMP(6) NOT NULL,
  FOREIGN KEY (uploader_id) REFERENCES users(id),
  FOREIGN KEY (post_id) REFERENCES posts(id)
);
CREATE INDEX attachments_post ON attachments(post_id);
CREATE INDEX attachments_pending ON attachments(created_at);
CREATE TABLE jobs (
  id VARCHAR(36) PRIMARY KEY,
  kind VARCHAR(20) NOT NULL,
  payload VARCHAR(500) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  next_attempt_at TIMESTAMP(6) NOT NULL,
  last_error VARCHAR(100) NULL
);
CREATE INDEX jobs_due ON jobs(next_attempt_at);
