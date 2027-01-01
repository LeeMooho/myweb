CREATE TABLE demo_seed_runs (
  seed_key VARCHAR(80) PRIMARY KEY,
  completed BOOLEAN NOT NULL DEFAULT FALSE
);
INSERT INTO demo_seed_runs(seed_key, completed) VALUES ('community-v1', FALSE);
