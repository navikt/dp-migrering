package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers.River
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageMetadata
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageProblems
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.withLoggingContext
import io.micrometer.core.instrument.MeterRegistry
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringSimuleringKontrollResultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding
import no.nav.dagpenger.migrering.konfigurasjon.Feature
import no.nav.dagpenger.migrering.konfigurasjon.unleash

class MigreringSimuleringKontrollResultatMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : River.PacketListener {
    companion object {
        private val logger = KotlinLogging.logger {}
        private val sikkerlogg = KotlinLogging.logger("tjenestekall.MigreringSimuleringKontrollResultatMottak")
    }

    init {
        River(rapidsConnection)
            .apply {
                precondition { it.requireValue("@event_name", MigreringSimuleringKontrollResultatMeldingV1.EVENT_NAME) }
                validate {
                    it.requireKey(
                        "migreringId",
                        "@id",
                    )
                }
            }.register(this)
    }

    override fun onPacket(
        packet: JsonMessage,
        context: MessageContext,
        metadata: MessageMetadata,
        meterRegistry: MeterRegistry,
    ) {
        if (unleash.isEnabled(Feature.START_MIGRERING.navn)) {
            withLoggingContext(
                "migreringId" to packet["migreringId"].asString(),
            ) {
                logger.info { "Mottok ${MigreringSimuleringKontrollResultatMeldingV1.EVENT_NAME} melding" }
                migreringMediator.håndterSimuleringKontrollResultat(
                    MottattMelding(
                        hendelse = MigreringSimuleringKontrollResultatMeldingV1.fra(packet),
                        packet = packet,
                    ),
                )
            }
        }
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
