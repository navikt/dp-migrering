package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageMetadata
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageProblems
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringSimuleringKontrollResultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class MigreringSimuleringKontrollResultatMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<MigreringSimuleringKontrollResultatMeldingV1>(MigreringSimuleringKontrollResultatMeldingV1.EVENT_NAME) {
    companion object {
        private val logger = KotlinLogging.logger {}
        private val sikkerlogg = KotlinLogging.logger("tjenestekall.MigreringSimuleringKontrollResultatMottak")
    }

    init {
        registrer(rapidsConnection) {
            validate {
                it.requireKey(
                    "migreringId",
                    "@id",
                )
            }
        }
    }

    override fun lesMelding(packet: JsonMessage): MigreringSimuleringKontrollResultatMeldingV1 =
        MigreringSimuleringKontrollResultatMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<MigreringSimuleringKontrollResultatMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterSimuleringKontrollResultat(melding, context)
    }

    override fun onError(
        problems: MessageProblems,
        context: MessageContext,
        metadata: MessageMetadata,
    ) {
        logger.warn { "Feil i melding om avbrutt migrering" }
        sikkerlogg.warn { "Feil i melding om avbrutt migrering: ${problems.toExtendedReport()}" }
    }
}
