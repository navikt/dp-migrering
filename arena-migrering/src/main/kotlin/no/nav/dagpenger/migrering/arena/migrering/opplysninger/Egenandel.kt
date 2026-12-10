package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.MigreringsKontekst
import java.math.BigDecimal
import java.util.UUID

class Egenandel : PengeOpplysningProdusent {
    override val rolle = OpplysningProdusent.Rolle.Resultat
    override val aktiv: Boolean = true
    override val opplysningsId: UUID = UUID.fromString("0194881f-943f-78d9-b874-00a4944c54ef")
    override val opplysningsNavn: String = "Egenandel"
    override val status: OpplysningProdusent.Status = OpplysningProdusent.Status.Alfa

    override suspend fun produser(kontekst: MigreringsKontekst): Opplysning<BigDecimal> {
        val opplysning = kontekst.sakTilMigrering.vedtakfakta.firstOrNull { it.kode == "EGENANDDP" }
        val endretOppl = kontekst.sakTilMigrering.vedtakfakta.firstOrNull { it.kode == "ENDREEGENA" }

        if (opplysning == null) {
            vedManglendeOpplysning()
        }

        return Opplysning(
            navn = opplysningsNavn,
            verdi = opplysning?.verdi?.toBigDecimal()?.add(endretOppl?.verdi?.toBigDecimal() ?: BigDecimal.ZERO),
            gyldigFraOgMed = opplysning?.gyldigFra,
            uuid = opplysningsId,
        )
    }
}
