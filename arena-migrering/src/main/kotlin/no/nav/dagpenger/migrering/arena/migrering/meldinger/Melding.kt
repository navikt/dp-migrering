package no.nav.dagpenger.migrering.arena.migrering.meldinger

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import no.nav.dagpenger.migrering.arena.migrering.MigreringRepository

fun JsonMessage.lagreMelding(migreringRepository: MigreringRepository) {
    migreringRepository.lagreMigreringMelding(
        melding = this,
    )
}
