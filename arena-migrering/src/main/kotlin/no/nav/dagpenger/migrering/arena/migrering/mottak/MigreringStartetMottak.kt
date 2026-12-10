package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringStartetMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringStartetMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringStartetMeldingV1>(MigreringStartetMeldingV1.EVENT_NAME) {
    init {
        registrer(rapidsConnection) {
            validate {
                it.requireKey(
                    "migreringId",
                    "@id",
                    "ident",
                )
            }
        }
    }

    override fun lesMelding(packet: JsonMessage): MigreringStartetMeldingV1 = MigreringStartetMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringStartetMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterMigreringStartet(melding, context)
    }
}
