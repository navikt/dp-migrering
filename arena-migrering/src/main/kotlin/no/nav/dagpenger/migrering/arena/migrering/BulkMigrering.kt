package no.nav.dagpenger.migrering.arena.migrering

import no.nav.dagpenger.uuid.UUIDv7
import java.time.LocalDateTime
import java.util.UUID

data class BulkMigrering(
    val id: UUID = UUIDv7.ny(),
    val opprettet: LocalDateTime = LocalDateTime.now(),
    val simulering: Boolean = false,
    val initiertAv: String,
    val migreringer: List<Migrering>,
)
