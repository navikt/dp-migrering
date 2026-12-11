package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringBekreftetMelding
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringBekreftetMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringBekreftetMelding>(MigreringBekreftetMelding.EVENT_NAME) {
    init {
        registrer(rapidsConnection) {
            validate {
                it.requireKey(
                    "migreringId",
                    "@id",
                    "ident",
                    "årsak",
                )
            }
        }
    }

    override fun lesMelding(packet: JsonMessage): MigreringBekreftetMelding = MigreringBekreftetMelding.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringBekreftetMelding>,
        context: MessageContext,
    ) {
        migreringMediator.håndterMigreringBekreftet(melding)
    }
}
