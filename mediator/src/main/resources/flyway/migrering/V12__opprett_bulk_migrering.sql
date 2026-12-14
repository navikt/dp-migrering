CREATE TABLE migrering_bulk
(
    bulk_migrering_id UUID PRIMARY KEY,
    opprettet         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    simulering        BOOLEAN     NOT NULL DEFAULT FALSE,
    initiert_av       TEXT        NOT NULL
);

ALTER TABLE migrering
    ADD COLUMN bulk_migrering_id UUID REFERENCES migrering_bulk (bulk_migrering_id);

CREATE INDEX migrering_bulk_migrering_id_idx
    ON migrering (bulk_migrering_id)
    WHERE bulk_migrering_id IS NOT NULL;
