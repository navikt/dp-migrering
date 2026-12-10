package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringOpplysningerMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringOpplysningerMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringOpplysningerMeldingV1>(MigreringOpplysningerMeldingV1.EVENT_NAME) {
    init {
        registrer(rapidsConnection) {
            validate {
                it.requireKey(
                    "migreringId",
                    "@id",
                    "ident",
                    "opplysninger",
                )
            }
        }
    }

    override fun lesMelding(packet: JsonMessage): MigreringOpplysningerMeldingV1 = MigreringOpplysningerMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringOpplysningerMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterOpplysninger(melding, context)
    }
}
