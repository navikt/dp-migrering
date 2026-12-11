alter table migrering
    alter column opprettet drop default;

alter table migrering
    alter column migrering_tidspunkt drop default;

alter table migrering
    add status text;

