ALTER TABLE game ADD COLUMN fingerprint VARCHAR(64);

ALTER TABLE game
    ADD CONSTRAINT uq_game_student_fingerprint UNIQUE (student_id, fingerprint);

ALTER TABLE game DROP CONSTRAINT uq_game_source_external;