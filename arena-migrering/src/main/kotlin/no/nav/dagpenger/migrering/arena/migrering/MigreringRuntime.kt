package no.nav.dagpenger.migrering.arena.migrering

import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import kotlinx.coroutines.CoroutineScope
import no.nav.dagpenger.migrering.arena.migrering.mottak.BehandlingOpprettetMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.ForslagTilBehandlingsresultatMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringAvbruttMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringBekreftetMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringManglendeOpplysningerMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringOpplysningerMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringSimuleringKontrollResultatMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringSimuleringResultatMottak
import no.nav.dagpenger.migrering.arena.migrering.mottak.MigreringStartetMottak

class MigreringRuntime(
    private val arenaMigreringRepository: ArenaMigreringRepository,
    private val migreringRepository: MigreringRepository,
    private val rapid: RapidsConnection,
    private val migreringsScope: CoroutineScope,
) {
    val migreringMediator =
        MigreringMediator(
            arenaMigreringRepository =
            arenaMigreringRepository,
            migreringRepository = migreringRepository,
            rapid = rapid,
            migreringsScope = migreringsScope,
        )

    fun registerMottak() {
        MigreringStartetMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        BehandlingOpprettetMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        ForslagTilBehandlingsresultatMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        MigreringAvbruttMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        MigreringManglendeOpplysningerMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        MigreringSimuleringResultatMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        MigreringSimuleringKontrollResultatMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        MigreringOpplysningerMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
        MigreringBekreftetMottak(
            rapidsConnection = rapid,
            migreringMediator = migreringMediator,
        )
    }
}
