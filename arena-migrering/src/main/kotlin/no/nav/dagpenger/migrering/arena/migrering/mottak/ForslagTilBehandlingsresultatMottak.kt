package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.meldinger.ForslagTilBehandlingsresultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding

internal class ForslagTilBehandlingsresultatMottak(
    rapidsConnection: RapidsConnection,
    private val migreringMediator: MigreringMediator,
) : MigreringMottak<ForslagTilBehandlingsresultatMeldingV1>(ForslagTilBehandlingsresultatMeldingV1.EVENT_NAME) {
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

    override fun lesMelding(packet: JsonMessage): ForslagTilBehandlingsresultatMeldingV1 =
        ForslagTilBehandlingsresultatMeldingV1.fra(packet)

    override fun håndter(
        melding: MottattMelding<ForslagTilBehandlingsresultatMeldingV1>,
        context: MessageContext,
    ) {
        migreringMediator.håndterForslagTilBehandlingsresultat(melding)
    }
}
