package no.nav.dagpenger.migrering.arena.migrering

import java.time.LocalDate

data class ArenaMigreringsutvalg(
    val sakId: Int,
    val migreringsDato: LocalDate,
)
