package no.nav.dagpenger.migrering.arena.migrering

import no.nav.dagpenger.uuid.UUIDv7
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class Migrering(
    val migreringId: UUID = UUIDv7.ny(),
    val ident: String,
    val personId: Int,
    val sakId: Int,
    val behandlingId: UUID? = null,
    val initiertAv: String,
    val opprettet: LocalDateTime = LocalDateTime.now(),
    val migreringTidspunkt: LocalDate,
    val simulering: Boolean = false,
    val status: Status = Status.Startet,
) {
    enum class Status {
        Startet,
        Bekreftet,
        Avbrutt,
        Ukjent,
    }
}
