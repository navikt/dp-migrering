package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.MigreringsKontekst
import java.time.LocalDate
import java.util.UUID

class Sisteforbruksdato : DatoOpplysningProdusent {
    override val rolle = OpplysningProdusent.Rolle.Fakta
    override val aktiv: Boolean = true
    override val status: OpplysningProdusent.Status = OpplysningProdusent.Status.Alfa

    override val opplysningsId: UUID = UUID.fromString("019cf5f9-b3ef-7464-8be7-a0f8c3d8f7b2")
    override val opplysningsNavn: String = "Siste forbruksdato"

    override suspend fun produser(kontekst: MigreringsKontekst): Opplysning<LocalDate> {
        val opplysning = kontekst.sakTilMigrering.sisteForbruksdato.firstOrNull { it.kode == "SISTEFORBRUKSDATO" }

        if (opplysning == null) {
            vedManglendeOpplysning()
        }

        return Opplysning(
            navn = opplysningsNavn,
            verdi = opplysning?.verdi,
            gyldigFraOgMed = opplysning?.gyldigFra,
            uuid = opplysningsId,
        )
    }
}
