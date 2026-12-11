package no.nav.dagpenger.migrering.arena.migrering

import java.time.LocalDate

data class ArenaMigreringsutvalg(
    val sakId: Int,
    val personId: Int,
    val migreringsDato: LocalDate,
)
