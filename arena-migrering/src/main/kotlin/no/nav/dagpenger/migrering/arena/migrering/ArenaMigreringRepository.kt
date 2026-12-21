@file:Suppress("SqlResolve")

package no.nav.dagpenger.migrering.arena.migrering

import kotliquery.Row
import kotliquery.Session
import kotliquery.queryOf
import kotliquery.sessionOf
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.InntektV1
import java.time.LocalDate
import java.time.LocalDateTime
import javax.sql.DataSource

val kunSisteVilkaar: Set<String> = setOf("VILKAR_1", "VILKAR_2", "VILKAR_3")

interface ArenaMigreringRepository {
    val dataSource: Lazy<DataSource>
    val inntektClient: InntektClientInterface

    private fun <R> session(block: (Session) -> R): R = sessionOf(dataSource.value).use(block)

    fun <T> select(
        sql: String,
        params: Map<String, Any?> = emptyMap(),
        extractor: (Row) -> T,
    ): List<T> =
        session { session ->
            session.run(
                queryOf(sql, params).map(extractor).asList,
            )
        }

    fun hentVedtakfakta(sakId: Int): List<ArenaSakMigrering.ArenaVedtakfaktaMigrering>

    fun hentVilkaarvurdering(
        sakId: Int,
        kunSisteVilkaar: Set<String>,
    ): List<ArenaSakMigrering.ArenaVilkaarMigrering>

    fun hentSisteVilkaarvurdering(
        sakId: Int,
        kunSisteVilkaar: Set<String>,
    ): List<ArenaSakMigrering.ArenaVilkaarMigrering>

    fun hentPersonInfo(sakId: Int): List<ArenaSakMigrering.ArenaPersonMigrering>

    fun hentFodselsdatoPerson(sakId: Int): List<ArenaSakMigrering.ArenaPersonFodselsdatoMigrering>

    fun hentRettighetkode(sakId: Int): List<ArenaSakMigrering.ArenaRetttighetstypeMigrering>

    fun hentGjenstaendeTeller(sakId: Int): List<ArenaSakMigrering.ArenaGjenstaendeTellerMigrering>

    fun hentInitiellTeller(sakId: Int): List<ArenaSakMigrering.ArenaInitiellTellerMigrering>

    suspend fun hentSakTilMigrering(
        sakId: Int,
        migreringTidspunkt: LocalDateTime,
    ): ArenaSakMigrering {
        // Har trukket ut hentVedtakfakta for å finne beregningsdato. Denne er parameter for å finne riktig grunnbeløp direkte i sql.
        val vedtakfakta = hentVedtakfakta(sakId)
        val beregningsdato = vedtakfakta.finnFaktaBeregningsdato()?.hentetBeregningsdato() ?: migreringTidspunkt.toLocalDate()

        return ArenaSakMigrering(
            vilkaarsVurderinger = hentVilkaarvurdering(sakId, kunSisteVilkaar),
            vedtakfakta = vedtakfakta,
            personopplysninger = hentPersonInfo(sakId),
            personFodselsdatoMigrering = hentFodselsdatoPerson(sakId),
            tidsbegrensetVedtak = emptyList(),
            rettighetstype = hentRettighetkode(sakId),
            inntekt = hentInntekt(sakId),
            erDeks = hentDeks(sakId),
            gjenstaendeTeller = hentGjenstaendeTeller(sakId),
            initiellTeller = hentInitiellTeller(sakId),
            aktfase = hentAktfase(sakId),
            sisteVilkaarVurdering = hentSisteVilkaarvurdering(sakId, kunSisteVilkaar),
            grunnbelop = hentGrunnbelop(beregningsdato),
            sisteForbruksdato = hentSisteForbruksdato(sakId),
        )
    }

    fun hentIdentForSak(sakId: Int): String

    suspend fun hentInntekt(sakId: Int): InntektV1?

    fun hentDeks(sakId: Int): List<ArenaSakMigrering.ArenaRetttighetstypeMigrering>

    fun hentAktfase(sakId: Int): List<ArenaSakMigrering.ArenaAktfaseMigrering>

    fun hentGrunnbelop(beregningsdato: LocalDate): List<ArenaSakMigrering.ArenaSatsMigrering>

    fun hentMigreringsutvalg(
        sakId: Int? = null,
        antall: Int? = null,
        dev: Boolean = false,
    ): List<ArenaMigreringsutvalg>

    fun hentSisteForbruksdato(sakId: Int): List<ArenaSakMigrering.ArenaForbruksdatoMigrering>
}
