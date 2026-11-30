package no.nav.dagpenger.migrering.arena.migrering.meldinger

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import no.nav.dagpenger.migrering.arena.migrering.MigreringRepository
import java.util.UUID

fun JsonMessage.lagreMelding(
    migreringId: UUID,
    ident: String,
    migreringRepository: MigreringRepository,
) {
    migreringRepository.lagreMigreringMelding(
        melding = this,
        ident = ident,
        migreringId = migreringId,
    )
}
