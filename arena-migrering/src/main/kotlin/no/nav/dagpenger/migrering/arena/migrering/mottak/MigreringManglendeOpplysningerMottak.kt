package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringManglendeOpplysningerMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringManglendeOpplysningerMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringManglendeOpplysningerMeldingV1>(MigreringManglendeOpplysningerMeldingV1.EVENT_NAME) {
    init {
        registrer(rapidsConnection) {
            validate {
                it.requireKey(
                    "migreringId",
                    "@id",
                    "ident",
                    "manglendeOpplysninger",
                    "opplysninger",
                )
            }
        }
    }

    override fun lesMelding(packet: JsonMessage): MigreringManglendeOpplysningerMeldingV1 =
        MigreringManglendeOpplysningerMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringManglendeOpplysningerMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterManglendeOpplysninger(melding, context)
    }
}
