ALTER TABLE markets ADD COLUMN admin_suspended boolean NOT NULL DEFAULT false;
CREATE INDEX markets_admin_filter_idx ON markets(sport,status,updated_at DESC);
CREATE INDEX audit_actor_created_idx ON audit_logs(actor_user_id,created_at DESC);
UPDATE app_metadata SET meta_value='16',updated_at=now() WHERE meta_key='schema_version';
