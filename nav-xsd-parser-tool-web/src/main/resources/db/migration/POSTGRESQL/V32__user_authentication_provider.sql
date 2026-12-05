ALTER TABLE app_user ADD COLUMN authentication_provider VARCHAR(32) NOT NULL DEFAULT 'LOCAL';
