create table if not exists migrering_melding
(
    melding_id   uuid primary key,
    migrering_id uuid  not null references migrering (migrering_id),
    ident        text  not null,
    melding      jsonb not null
);