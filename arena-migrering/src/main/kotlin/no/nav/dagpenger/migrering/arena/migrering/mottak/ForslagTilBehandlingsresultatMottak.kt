package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers.River
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageMetadata
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import io.github.oshai.kotlinlogging.KotlinLogging
import io.micrometer.core.instrument.MeterRegistry
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.ForslagTilBehandlingsresultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

class ForslagTilBehandlingsresultatMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : River.PacketListener {
    companion object {
        private val logger = KotlinLogging.logger {}
    }

    init {
        River(rapidsConnection)
            .apply {
                precondition {
                    it.requireValue("@event_name", "forslag_til_behandlingsresultat")
                    it.requireValue("behandletHendelse.type", "Migrering")
                }
                validate {
                    it.requireKey(
                        "behandletHendelse",
                        "behandletHendelse.id",
                        "behandlingId",
                        "@id",
                        "ident",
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
        vedMigreringEnabled {
            migreringMediator.håndterForslagTilBehandlingsresultat(
                MottattMelding(
                    hendelse = ForslagTilBehandlingsresultatMeldingV1.fra(packet),
                    packet = packet,
                ),
            )
        }
    }
}
