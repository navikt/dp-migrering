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
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringManglendeOpplysningerMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding
import no.nav.dagpenger.migrering.konfigurasjon.Feature
import no.nav.dagpenger.migrering.konfigurasjon.unleash

class MigreringManglendeOpplysningerMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : River.PacketListener {
    companion object {
        private val logger = KotlinLogging.logger {}
        private val sikkerlogg = KotlinLogging.logger("tjenestekall.MigreringManglendeOpplysningerMottak")
    }

    init {
        River(rapidsConnection)
            .apply {
                precondition { it.requireValue("@event_name", MigreringManglendeOpplysningerMeldingV1.EVENT_NAME) }
                validate {
                    it.requireKey(
                        "migreringId",
                        "@id",
                        "ident",
                        "manglendeOpplysninger",
                        "opplysninger",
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
                logger.info { "Mottok melding om manglende opplysninger for migrering" }
                val hendelse =
                    lesMeldingEllerAvvis(packet, MigreringManglendeOpplysningerMeldingV1.EVENT_NAME, logger) {
                        MigreringManglendeOpplysningerMeldingV1.fra(packet)
                    } ?: return
                migreringMediator.håndterManglendeOpplysninger(
                    MottattMelding(hendelse = hendelse, packet = packet),
                    context,
                )
            }
        }
    }

    override fun onError(
        problems: MessageProblems,
        context: MessageContext,
        metadata: MessageMetadata,
    ) {
        logger.info { "Feil i melding om manglende opplysninger for migrering" }
        sikkerlogg.info { "Feil i melding om manglende opplysninger for migrering: ${problems.toExtendedReport()}" }
    }
}
