package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.MigreringsKontekst
import no.nav.dagpenger.migrering.arena.migrering.finnFaktaBeregningsdato
import no.nav.dagpenger.migrering.arena.migrering.hentetBeregningsdato
import java.time.LocalDate
import java.util.UUID

// Arena: dp-behandling setter dette fra migreringsdato
class Provingsdato : DatoOpplysningProdusent {
    override val rolle = OpplysningProdusent.Rolle.Resultat
    override val aktiv: Boolean = true
    override val status: OpplysningProdusent.Status = OpplysningProdusent.Status.Dummy
    override val opplysningsId: UUID = UUID.fromString("0194881f-91d1-7df2-ba1d-4533f37fcc76")
    override val opplysningsNavn: String = "Prøvingsdato"

    override suspend fun produser(kontekst: MigreringsKontekst): Opplysning<LocalDate> {
        // beregningsdato er satt i ArenaSakMigrering ved migreringstidspunkt
        // Migreringstidspunkt settes som default.
        val opplysning = kontekst.sakTilMigrering.vedtakfakta.finnFaktaBeregningsdato()

        if (opplysning == null) {
            vedManglendeOpplysning()
        }

        return Opplysning(
            navn = opplysningsNavn,
            verdi = opplysning?.hentetBeregningsdato() ?: kontekst.opprettetTidspunkt.toLocalDate(),
            gyldigFraOgMed = opplysning?.gyldigFra ?: kontekst.opprettetTidspunkt.toLocalDate(),
            uuid = opplysningsId,
        )
    }
}
