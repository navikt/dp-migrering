package no.nav.dagpenger.migrering.arena.migrering

import no.nav.dagpenger.inntekt.v1.Inntekt
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Finner beregningsdato og bruker denne for å finne grunnbeløp. Måtte trekkes ut pga dette.
private val beregningsdatoFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy")

internal fun List<ArenaSakMigrering.ArenaVedtakfaktaMigrering>.finnFaktaBeregningsdato() = firstOrNull { it.kode == "DPBERDATO" }

internal fun ArenaSakMigrering.ArenaVedtakfaktaMigrering.hentetBeregningsdato(): LocalDate = LocalDate.parse(verdi, beregningsdatoFormat)

data class ArenaSakMigrering(
    val vilkaarsVurderinger: List<ArenaVilkaarMigrering>,
    val vedtakfakta: List<ArenaVedtakfaktaMigrering>,
    val personopplysninger: List<ArenaPersonMigrering>,
    val personFodselsdatoMigrering: List<ArenaPersonFodselsdatoMigrering>,
    val rettighetstype: List<ArenaRetttighetstypeMigrering>,
    val tidsbegrensetVedtak: List<ArenaTidsbegrensetVedtakMigrering>,
    val inntekt: Inntekt?,
    val erDeks: List<ArenaRetttighetstypeMigrering>,
    val gjenstaendeTeller: List<ArenaGjenstaendeTellerMigrering>,
    val initiellTeller: List<ArenaInitiellTellerMigrering>,
    val aktfase: List<ArenaAktfaseMigrering>,
    val sisteVilkaarVurdering: List<ArenaVilkaarMigrering>,
    val grunnbelop: List<ArenaSatsMigrering>,
    val sisteForbruksdato: List<ArenaForbruksdatoMigrering>,
) {
    data class ArenaVedtakfaktaMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaVilkaarMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaPersonMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaPersonFodselsdatoMigrering(
        val kode: String,
        val verdi: LocalDate?,
        val gyldigFra: LocalDate?,
    )

    data class ArenaRetttighetstypeMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaForbrukteDagerMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaTidsbegrensetVedtakMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaAktfaseMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaGjenstaendeTellerMigrering(
        val kode: String,
        val kodetype: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaInitiellTellerMigrering(
        val kode: String,
        val kodetype: String,
        val verdi: String,
        val gyldigFra: LocalDate,
    )

    data class ArenaSatsMigrering(
        val kode: String,
        val verdi: String,
        val gyldigFra: LocalDate,
        val gyldigTil: LocalDate?,
    )

    data class ArenaForbruksdatoMigrering(
        val kode: String,
        val verdi: LocalDate,
        val gyldigFra: LocalDate,
    )
}
