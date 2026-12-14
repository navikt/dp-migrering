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
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MedMigrering
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding
import no.nav.dagpenger.migrering.logging.TeamLogg
import tools.jackson.core.JacksonException

internal abstract class MigreringMottak<T : MedMigrering>(
    private val eventNavn: String,
) : River.PacketListener {
    companion object {
        private val logger = KotlinLogging.logger {}
    }

    private val teamLogg = TeamLogg(this::class)

    protected fun registrer(
        rapidsConnection: RapidsConnection,
        konfigurer: River.() -> Unit,
    ) {
        River(rapidsConnection)
            .apply {
                precondition {
                    it.requireValue("@event_name", eventNavn)
                }
                validate {
                    it.interestedIn("migreringId", "behandletHendelse.id")
                }
                konfigurer()
            }.register(this)
    }

    final override fun onPacket(
        packet: JsonMessage,
        context: MessageContext,
        metadata: MessageMetadata,
        meterRegistry: MeterRegistry,
    ) {
        withLoggingContext(
            "migreringId" to packet.migreringId(),
            "meldingId" to packet.id,
        ) {
            logger.info { "Mottok $eventNavn melding" }
            vedMigreringEnabled {
                val hendelse = lesMeldingEllerAvvis(packet)
                håndter(MottattMelding(hendelse = hendelse, packet = packet), context)
            }
        }
    }

    override fun onError(
        problems: MessageProblems,
        context: MessageContext,
        metadata: MessageMetadata,
    ) {
        logger.info {
            "Feil i melding $eventNavn for migrering"
        }
        teamLogg.info {
            "Feil i melding $eventNavn for migrering: ${problems.toExtendedReport()}"
        }
    }

    protected abstract fun lesMelding(packet: JsonMessage): T

    private fun lesMeldingEllerAvvis(packet: JsonMessage): T? =
        try {
            lesMelding(packet)
        } catch (e: JacksonException) {
            logger.error {
                "Avviste ugyldig $eventNavn: meldingId=${packet.id}, " +
                    "migreringId=${packet.migreringId()}, feil=${e.javaClass.simpleName}"
            }
            teamLogg.error(
                "meldingId" to packet.id,
                "migreringId" to packet.migreringId(),
                cause = e,
            ) {
                "Avviste ugyldig $eventNavn: meldingId=${packet.id}, " +
                    "migreringId=${packet.migreringId()}, feil=${e.javaClass.simpleName}" +
                    "exception=$e"
            }
            null
        }

    protected abstract fun håndter(
        melding: MottattMelding<T>,
        context: MessageContext,
    )
}
