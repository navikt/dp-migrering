package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.dagpenger.migrering.arena.migrering.MigreringsKontekst
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

// Arena: ? vedtakfakta GRUNN ???
class Grunnbelop : PengeOpplysningProdusent {
    override val rolle = OpplysningProdusent.Rolle.Fakta
    override val aktiv: Boolean = true
    override val status: OpplysningProdusent.Status = OpplysningProdusent.Status.Alfa

    companion object {
        val logger = KotlinLogging.logger {}
    }

    override val opplysningsId: UUID = UUID.fromString("0194881f-9413-77ce-92ec-d29700f04243")
    override val opplysningsNavn: String = "Grunnbeløp"

    override suspend fun produser(kontekst: MigreringsKontekst): Opplysning<BigDecimal> {
        val datoFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy")
        val beregningsdato =
            kontekst.sakTilMigrering.vedtakfakta.firstOrNull { it.kode == "DPBERDATO" }?.verdi?.let {
                LocalDate.parse(it, datoFormat)
            } ?: kontekst.opprettetTidspunkt.toLocalDate()
        val grunnbelop =
            kontekst.sakTilMigrering.grunnbelop.firstOrNull { grunnbelop ->
                grunnbelop.kode == "GRUNNBELOP" &&
                    !beregningsdato.isBefore(grunnbelop.gyldigFra) &&
                    grunnbelop.gyldigTil?.let { !beregningsdato.isAfter(it) } ?: true
            }

        if (grunnbelop == null) {
            vedManglendeOpplysning()
        }

        return Opplysning(
            navn = opplysningsNavn,
            verdi = grunnbelop?.verdi?.toBigDecimal(),
            gyldigFraOgMed = grunnbelop?.gyldigFra,
            uuid = opplysningsId,
        )
    }
}
