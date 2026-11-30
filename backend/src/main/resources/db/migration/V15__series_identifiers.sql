-- Provider identifiers may be longer than Steam map IDs.
ALTER TABLE markets ALTER COLUMN match_id TYPE varchar(64);
ALTER TABLE bets ALTER COLUMN match_id TYPE varchar(64);
ALTER TABLE market_results ALTER COLUMN match_id TYPE varchar(64);
ALTER TABLE settlements ALTER COLUMN match_id TYPE varchar(64);
UPDATE app_metadata SET meta_value='15', updated_at=now() WHERE meta_key='schema_version';
