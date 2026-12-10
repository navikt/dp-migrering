package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.BehandlingOpprettetMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class BehandlingOpprettetMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<BehandlingOpprettetMeldingV1>(BehandlingOpprettetMeldingV1.EVENT_NAME) {
    init {
        registrer(rapidsConnection) {
            precondition {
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
        }
    }

    override fun lesMelding(packet: JsonMessage): BehandlingOpprettetMeldingV1 = BehandlingOpprettetMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<BehandlingOpprettetMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterBehandlingOpprettet(melding)
    }
}
