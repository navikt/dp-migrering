package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageMetadata
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageProblems
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringSimuleringResultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringSimuleringResultatMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringSimuleringResultatMeldingV1>(MigreringSimuleringResultatMeldingV1.EVENT_NAME) {
    companion object {
        private val logger = KotlinLogging.logger {}
        private val sikkerlogg = KotlinLogging.logger("tjenestekall.MigreringSimuleringResultatMottak")
    }

    init {
        registrer(rapidsConnection) {
            validate {
                it.requireKey(
                    "migreringId",
                    "@id",
                    "ident",
                    "simulerteOpplysninger",
                )
                it.requireValue("simulering", true)
            }
        }
    }

    override fun lesMelding(packet: JsonMessage): MigreringSimuleringResultatMeldingV1 = MigreringSimuleringResultatMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringSimuleringResultatMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterSimuleringResultat(melding, context)
    }

    override fun onError(
        problems: MessageProblems,
        context: MessageContext,
        metadata: MessageMetadata,
    ) {
        logger.info { "Feil i melding om simulering resultat migrering" }
        sikkerlogg.info { "Feil i melding om simulering resultat migrering: ${problems.toExtendedReport()}" }
    }
}
