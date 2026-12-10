package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringAvbruttMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringAvbruttMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringAvbruttMeldingV1>(MigreringAvbruttMeldingV1.EVENT_NAME) {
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

    override fun lesMelding(packet: JsonMessage): MigreringAvbruttMeldingV1 = MigreringAvbruttMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringAvbruttMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterMigreringAvbrutt(melding, context)
    }
}
