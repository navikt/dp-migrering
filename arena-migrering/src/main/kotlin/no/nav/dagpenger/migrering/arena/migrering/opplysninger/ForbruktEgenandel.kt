package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.MigreringsKontekst
import java.math.BigDecimal
import java.util.UUID

// Arena: kvotebruk EGENA - henter initiell egenandel og trekker fra gjenstående
class ForbruktEgenandel : PengeOpplysningProdusent {
    override val rolle = OpplysningProdusent.Rolle.Resultat
    override val aktiv: Boolean = true
    override val status: OpplysningProdusent.Status = OpplysningProdusent.Status.Alfa
    override val opplysningsId: UUID = UUID.fromString("01973a27-d8b3-7ffd-a81a-a3826963b079")
    override val opplysningsNavn: String = "Forbrukt egenandel"

    override suspend fun produser(kontekst: MigreringsKontekst): Opplysning<BigDecimal> {
        val opplysningGjen =
            kontekst.sakTilMigrering.gjenstaendeTeller.firstOrNull { it.kode == "GJENTELLER" && it.kodetype == "EGENA" }
        val opplysningInit =
            kontekst.sakTilMigrering.initiellTeller.firstOrNull { it.kode == "INITTELLER" && it.kodetype == "EGENA" }

        if (opplysningGjen == null || opplysningInit == null) {
            vedManglendeOpplysning()
        }

        return Opplysning(
            navn = opplysningsNavn,
            verdi =
                (opplysningInit?.verdi?.toBigDecimal() ?: BigDecimal.ZERO).minus(opplysningGjen?.verdi?.toBigDecimal() ?: BigDecimal.ZERO),
            gyldigFraOgMed = kontekst.opprettetTidspunkt.toLocalDate(),
            uuid = opplysningsId,
        )
    }
}
