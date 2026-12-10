package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.BarnListe
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.InntektV1
import tools.jackson.databind.annotation.JsonDeserialize
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@ConsistentCopyVisibility
@JsonDeserialize(using = OpplysningDeserializer::class)
data class Opplysning<T : Any> internal constructor(
    val navn: String,
    val verdi: T?,
    val gyldigFraOgMed: LocalDate?,
    val uuid: UUID,
    val datatype: Datatype,
) {
    companion object {
        operator fun invoke(
            navn: String,
            verdi: BigDecimal?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<BigDecimal>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Penger)

        operator fun invoke(
            navn: String,
            verdi: String?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<String>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Tekst)

        operator fun invoke(
            navn: String,
            verdi: LocalDate?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<LocalDate>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Dato)

        operator fun invoke(
            navn: String,
            verdi: Boolean?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<Boolean>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Boolsk)

        operator fun invoke(
            navn: String,
            verdi: Int?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<Int>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Heltall)

        operator fun invoke(
            navn: String,
            verdi: Double?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<Double>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Desimaltall)

        operator fun invoke(
            navn: String,
            verdi: BarnListe?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<BarnListe>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Barn)

        operator fun invoke(
            navn: String,
            verdi: InntektV1?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<InntektV1>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Inntekt)

        fun ulid(
            navn: String,
            verdi: String?,
            gyldigFraOgMed: LocalDate?,
            uuid: UUID,
        ) = Opplysning<String>(navn, verdi, gyldigFraOgMed, uuid, Datatype.Ulid)
    }
}
