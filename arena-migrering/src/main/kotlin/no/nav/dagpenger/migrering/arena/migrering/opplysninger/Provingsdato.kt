package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.MigreringsKontekst
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

// Arena: dp-behandling setter dette fra migreringsdato
class Provingsdato : DatoOpplysningProdusent {
    override val rolle = OpplysningProdusent.Rolle.Resultat
    override val aktiv: Boolean = true
    override val status: OpplysningProdusent.Status = OpplysningProdusent.Status.Dummy
    override val opplysningsId: UUID = UUID.fromString("0194881f-91d1-7df2-ba1d-4533f37fcc76")
    override val opplysningsNavn: String = "Prøvingsdato"

    override suspend fun produser(kontekst: MigreringsKontekst): Opplysning<LocalDate> {
        val datoFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy")
        val opplysning = kontekst.sakTilMigrering.vedtakfakta.firstOrNull { it.kode == "DPBERDATO" }

        if (opplysning == null) {
            vedManglendeOpplysning()
        }

        return Opplysning(
            navn = opplysningsNavn,
            verdi = kontekst.opprettetTidspunkt.toLocalDate(),
//            verdi = opplysning?.verdi?.let { LocalDate.parse(it, datoFormat) } ?: kontekst.opprettetTidspunkt.toLocalDate(),
            gyldigFraOgMed = kontekst.opprettetTidspunkt.toLocalDate(),
            uuid = opplysningsId,
        )
    }
}
