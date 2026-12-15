@file:Suppress("SqlResolve")

package no.nav.dagpenger.migrering.arena.migrering

import io.github.oshai.kotlinlogging.KotlinLogging
import no.nav.dagpenger.inntekt.v1.Inntekt
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.InntektV1
import no.nav.dagpenger.migrering.objectMapper
import java.time.LocalDateTime
import javax.sql.DataSource

class ArenaMigreringOracleRepository(
    override val dataSource: Lazy<DataSource>,
    override val inntektClient: InntektClientInterface,
) : ArenaMigreringRepository {
    companion object {
        private val logger = KotlinLogging.logger {}
    }

    override fun hentVedtakfakta(sakId: Int): List<ArenaSakMigrering.ArenaVedtakfaktaMigrering> {
        val select =
            select(
                // language=oracle
                """
                SELECT vedtakfaktakode
                     , vedtakverdi
                     , mod_dato
                FROM   vedtakfakta
                WHERE  (vedtak_id, vedtakfaktakode) IN (
                         SELECT FIRST_VALUE( vefa.vedtak_id ) OVER ( PARTITION BY vefa.vedtakfaktakode ORDER BY vedt.fra_dato DESC ) vedtak_id
                              , vefa.vedtakfaktakode
                         FROM   vedtak vedt
                         JOIN   vedtakfakta vefa ON vefa.vedtak_id = vedt.vedtak_id
                         WHERE  vedt.sak_id = :sakId
                         AND    vedt.rettighetkode IN ('DAGO','PERM','FISK','LONN')
                         AND    vedt.utfallkode = 'JA'
                         AND    vedt.fra_dato <= NVL(vedt.til_dato, vedt.fra_dato)
                         AND    vedt.vedtaktypekode IN ('O','E','G','S')
                         AND    vedt.vedtakstatuskode IN ('IVERK', 'AVSLU')
                         AND    vefa.vedtakverdi IS NOT NULL
                       )
                AND    vedtakverdi IS NOT NULL
                """.trimIndent(),
                mapOf("sakId" to sakId),
            ) { row ->
                ArenaSakMigrering.ArenaVedtakfaktaMigrering(
                    kode = row.string("vedtakfaktakode"),
                    verdi = row.string("vedtakverdi"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentVilkaarvurdering(
        sakId: Int,
        kunSisteVilkaar: Set<String>,
    ): List<ArenaSakMigrering.ArenaVilkaarMigrering> {
        val vilkaarParams = kunSisteVilkaar.mapIndexed { index, _ -> ":kunSisteVilkaar$index" }
        val select =
            select(
                // language=oracle
                """
                SELECT vilkaarkode
                     , vilkaarstatuskode
                     , mod_dato
                FROM   vilkaarvurdering
                WHERE  vilkaarvurdering_id IN (
                         SELECT FIRST_VALUE( vilk.vilkaarvurdering_id ) OVER ( PARTITION BY vilk.vilkaarkode ORDER BY vedt.fra_dato DESC ) vilkaarvurdering_id
                         FROM   vedtak vedt
                         JOIN   vilkaarvurdering vilk ON vilk.vedtak_id = vedt.vedtak_id
                         WHERE  vedt.sak_id = :sakId
                         AND    vedt.rettighetkode IN ('DAGO','PERM','FISK','LONN')
                         AND    vedt.utfallkode = 'JA'
                         AND    vedt.fra_dato <= NVL(vedt.til_dato, vedt.fra_dato)
                         AND    vedt.vedtaktypekode IN ('O','E','G','S')
                         AND    vedt.vedtakstatuskode IN ('IVERK', 'AVSLU')
                         AND    vilk.vilkaarstatuskode IN ('J', 'N')
                         AND    vilk.vilkaarkode NOT IN (${vilkaarParams.joinToString(", ")})
                       )
                """.trimIndent(),
                mapOf(
                    "sakId" to sakId,
                ) + kunSisteVilkaar.mapIndexed { index, vilkaar -> "kunSisteVilkaar$index" to vilkaar },
            ) { row ->
                ArenaSakMigrering.ArenaVilkaarMigrering(
                    kode = row.string("vilkaarkode"),
                    verdi = row.string("vilkaarstatuskode"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentSisteVilkaarvurdering(
        sakId: Int,
        kunSisteVilkaar: Set<String>,
    ): List<ArenaSakMigrering.ArenaVilkaarMigrering> {
        val vilkaarParams = kunSisteVilkaar.mapIndexed { index, _ -> ":kunSisteVilkaar$index" }
        val select =
            select(
                // language=oracle
                """
                SELECT vilk.vilkaarkode
                     , vilk.vilkaarstatuskode
                     , vilk.mod_dato
                FROM   vedtak vedt
                JOIN   vilkaarvurdering vilk ON vilk.vedtak_id = vedt.vedtak_id
                WHERE  vedt.sak_id = :sakId
                AND    vedt.rettighetkode IN ('DAGO','PERM','FISK','LONN')
                AND    vedt.utfallkode = 'JA'
                AND    SYSDATE BETWEEN vedt.fra_dato AND NVL( vedt.til_dato, SYSDATE )
                AND    vedt.vedtaktypekode IN ('O','E','G')
                AND    vedt.vedtakstatuskode IN ('IVERK')
                AND    vilk.vilkaarstatuskode IN ('J', 'N')
                AND    vilk.vilkaarkode IN (${vilkaarParams.joinToString(", ")})
                """.trimIndent(),
                mapOf(
                    "sakId" to sakId,
                ) + kunSisteVilkaar.mapIndexed { index, vilkaar -> "kunSisteVilkaar$index" to vilkaar },
            ) { row ->
                ArenaSakMigrering.ArenaVilkaarMigrering(
                    kode = row.string("vilkaarkode"),
                    verdi = row.string("vilkaarstatuskode"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentPersonInfo(sakId: Int): List<ArenaSakMigrering.ArenaPersonMigrering> {
        val select =
            select(
                // language=oracle
                """
                SELECT 'RETTIGHETSGRUPPEKODE'   AS kolonne
                     , p.rettighetsgruppekode   AS kolonneverdi
                     , p.mod_dato
                FROM   person p
                     , sak s
                WHERE  s.sak_id = :sakId
                AND    s.tabellnavnalias = 'PERS'
                AND    s.objekt_id = p.person_id 
                UNION ALL
                SELECT 'FORMIDLINGSGRUPPEKODE' AS kolonne
                     , p.formidlingsgruppekode AS kolonneverdi
                     , p.mod_dato
                FROM   person p
                     , sak s
                WHERE  s.sak_id = :sakId
                AND    s.tabellnavnalias = 'PERS'
                AND    s.objekt_id = p.person_id 
                """.trimIndent(),
                mapOf("sakId" to sakId),
            ) { row ->
                ArenaSakMigrering.ArenaPersonMigrering(
                    kode = row.string("kolonne"),
                    verdi = row.string("kolonneverdi"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentFodselsdatoPerson(sakId: Int): List<ArenaSakMigrering.ArenaPersonFodselsdatoMigrering> {
        val select =
            select(
                // language=oracle
                """
                SELECT 'FODSELSDATO'   AS kolonne
                     , p.fodselsdato   AS kolonneverdi 
                     , p.dato_fra      AS mod_dato
                FROM   person p
                     , sak s
                WHERE  s.sak_id = :sakId
                AND    s.tabellnavnalias = 'PERS'
                AND    s.objekt_id = p.person_id 
                """.trimIndent(),
                mapOf("sakId" to sakId),
            ) { row ->
                ArenaSakMigrering.ArenaPersonFodselsdatoMigrering(
                    kode = row.string("kolonne"),
                    verdi = row.localDate("kolonneverdi"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentRettighetkode(sakId: Int): List<ArenaSakMigrering.ArenaRetttighetstypeMigrering> {
        val select =
            select(
                // language=oracle
                """
                SELECT 'RETTIGHETKODE' AS kolonne
                     , rettighetkode
                     , fra_dato
                FROM   vedtak vedt
                WHERE  vedt.sak_id = :sakId
                AND    vedt.rettighetkode IN ('DAGO','PERM','FISK','LONN')
                AND    vedt.utfallkode = 'JA'
                AND    SYSDATE BETWEEN vedt.fra_dato AND NVL( vedt.til_dato, SYSDATE )
                AND    vedt.vedtaktypekode IN ('O','E','G')
                AND    vedt.vedtakstatuskode = 'IVERK'
                ORDER BY vedt.til_dato DESC NULLS FIRST,
                         vedt.fra_dato DESC,
                         vedt.mod_dato DESC
                FETCH FIRST 1 ROW ONLY
                """.trimIndent(),
                mapOf("sakId" to sakId),
            ) { row ->
                ArenaSakMigrering.ArenaRetttighetstypeMigrering(
                    kode = row.string("kolonne"),
                    verdi = row.string("rettighetkode"),
                    gyldigFra = row.localDate("fra_dato"),
                )
            }
        return select
    }

    override fun hentGjenstaendeTeller(sakId: Int): List<ArenaSakMigrering.ArenaGjenstaendeTellerMigrering> {
        val select =
            select(
                // language=oracle
                """
                SELECT 'GJENTELLER'          AS kolonne
                     , kb.kvotetypekode      AS kvotetypekode
                     , bl.verdi              AS verdi
                     , bl.mod_dato           AS mod_dato
                FROM   KVOTEBRUK kb
                     , BEREGNINGSLEDD bl 
                     , SAK s
                WHERE  kb.kvotebruk_id = bl.objekt_id_kilde
                AND    bl.tabellnavnalias_kilde='KVOTBR'
                AND    s.tabellnavnalias = 'PERS'
                AND    s.objekt_id = bl.person_id
                AND    s.sak_id = :sakId                
                """.trimIndent(),
                mapOf("sakId" to sakId),
            ) { row ->
                ArenaSakMigrering.ArenaGjenstaendeTellerMigrering(
                    kode = row.string("kolonne"),
                    kodetype = row.string("kvotetypekode"),
                    verdi = row.string("verdi"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentInitiellTeller(sakId: Int): List<ArenaSakMigrering.ArenaInitiellTellerMigrering> {
        val select =
            select(
                // language=oracle
                """
                WITH pers AS ( SELECT s.objekt_id person_id
                               FROM   sak s
                               WHERE  s.tabellnavnalias = 'PERS' 
                               AND    s.sak_id = :sakId ) 
                SELECT 'INITTELLER'              AS kolonne
                     , kb.kvotetypekode          AS kvotetypekode
                     , kb.antall_bevegelse       AS verdi
                     , kb.dato_hendelse          AS mod_dato
                FROM   kvotebruk kb 
                JOIN   pers p ON p.person_id = kb.person_id
                WHERE  kb.posteringtypekode IN ('INIT','NULLE') 
                AND    kb.kvotebruk_id = ( SELECT MAX(kb2.kvotebruk_id) 
                                           FROM   kvotebruk kb2
                                           WHERE  kb2.person_id = kb.person_id
                                           AND    kb2.posteringtypekode IN ('INIT','NULLE')
                                           AND    kb2.kvotetypekode = kb.kvotetypekode
                                           AND    kb2.dato_hendelse >= ( SELECT MAX(kb3.dato_hendelse) 
                                                                         FROM   kvotebruk kb3
                                                                         WHERE  kb3.person_id = kb.person_id
                                                                         AND    kb3.posteringtypekode IN ('INIT','NULLE')
                                                                         AND    kb3.kvotetypekode = kb.kvotetypekode))
                """.trimIndent(),
                mapOf("sakId" to sakId),
            ) { row ->
                ArenaSakMigrering.ArenaInitiellTellerMigrering(
                    kode = row.string("kolonne"),
                    kodetype = row.string("kvotetypekode"),
                    verdi = row.string("verdi"),
                    gyldigFra = row.localDate("mod_dato"),
                )
            }
        return select
    }

    override fun hentIdentForSak(sakId: Int): String {
        select(
            // language=oracle
            """
            SELECT pers.fodselsnr
            FROM   sak
            JOIN   person pers ON pers.person_id = sak.objekt_id
            WHERE  sak.sak_id = :sakId
            """.trimIndent(),
            mapOf("sakId" to sakId),
        ) { row ->
            row.string("fodselsnr")
        }.firstOrNull()?.let { return it }
        throw IllegalStateException("Fant ikke ident for sakId: $sakId")
    }

    override suspend fun hentInntekt(sakId: Int): InntektV1? {
        val hentInntekt = hentInntektFraArena(sakId)
        hentInntekt ?: return null
        return inntektClient.hentInntekt(hentInntekt.inntektsId)
    }

    private fun hentInntektFraArena(sakId: Int): Inntekt? {
        // Kolon i datoformatet må siteres for å unngå navngitte Kotliquery-parametere.
        // language=oracle
        return select(
            """
            SELECT JSON_OBJECT( 'inntektsId'      VALUE ( SELECT vedtakverdi
                                                            FROM   vedtakfakta
                                                            WHERE  vedtak_id = vedt.vedtak_id
                                                            AND    vedtakfaktakode = 'DDIDINNTGR' ) 
                                , 'inntektsListe'   VALUE (SELECT JSON_ARRAYAGG( 
                                                                    JSON_OBJECT( 'årMåned' VALUE aar_mnd
                                                                               , 'klassifiserteInntekter' VALUE JSON_ARRAY(
                                                                                   JSON_OBJECT( 'beløp'   VALUE TO_NUMBER(belop, '999999999.99')
                                                                                              , 'inntektKlasse' VALUE 'ARBEIDSINNTEKT' ))
                                                                               , 'harAvvik' VALUE NULL ) )
                                                           FROM   ( SELECT intp.vedtakverdi aar_mnd, belo.vedtakverdi belop
                                                                    FROM   vedtakfakta intp
                                                                    JOIN   vedtakfakta belo ON belo.vedtak_id = intp.vedtak_id 
                                                                                           AND belo.vedtakfaktakode = 'INTTREDS'
                                                                    WHERE  intp.vedtak_id = vedt.vedtak_id
                                                                    AND    intp.vedtakfaktakode = 'INTP3SLUTT'
                                                                    UNION ALL
                                                                    SELECT intp.vedtakverdi aar_mnd, belo.vedtakverdi belop
                                                                    FROM   vedtakfakta intp
                                                                    JOIN   vedtakfakta belo ON belo.vedtak_id = intp.vedtak_id 
                                                                                           AND belo.vedtakfaktakode = 'INTNESTS'
                                                                    WHERE  intp.vedtak_id = vedt.vedtak_id
                                                                    AND    intp.vedtakfaktakode = 'INTP2SLUTT'
                                                                    UNION ALL
                                                                    SELECT intp.vedtakverdi aar_mnd, belo.vedtakverdi belop
                                                                    FROM   vedtakfakta intp
                                                                    JOIN   vedtakfakta belo ON belo.vedtak_id = intp.vedtak_id 
                                                                                           AND belo.vedtakfaktakode = 'INTSISTE'
                                                                    WHERE  intp.vedtak_id = vedt.vedtak_id
                                                                    AND    intp.vedtakfaktakode = 'INTP1SLUTT' ) ) 
                                , 'manueltRedigert'               VALUE CASE ( SELECT vedtakverdi
                                                                                 FROM   vedtakfakta
                                                                                 WHERE  vedtak_id = vedt.vedtak_id
                                                                                 AND    vedtakfaktakode = 'MANREGINNT' )
                                                                            WHEN 'J' THEN 'true' ELSE 'false'
                                                                          END FORMAT JSON
                               , 'begrunnelseManueltRedigert'     VALUE ( SELECT begr.vedtakverdi
                                                                          FROM   vedtakfakta begr
                                                                          JOIN   vedtakfakta mreg ON mreg.vedtak_id = begr.vedtak_id AND mreg.vedtakfaktakode = 'MANREGINNT'
                                                                          WHERE  begr.vedtak_id = vedt.vedtak_id
                                                                          AND    begr.vedtakfaktakode = 'BERBESKR'
                                                                          AND    mreg.vedtakverdi = 'J' )
                               , 'sisteAvsluttendeKalenderMåned'  VALUE ( SELECT vedtakverdi
                                                                          FROM   vedtakfakta
                                                                          WHERE  vedtak_id = vedt.vedtak_id
                                                                          AND    vedtakfaktakode = 'INTP1SLUTT' )
                               , 'hentetTidspunkt'                VALUE ( SELECT reg_dato
                                                                          FROM   vedtakfakta
                                                                          WHERE  vedtak_id = vedt.vedtak_id
                                                                          AND    vedtakfaktakode = 'DDIDINNTGR' ) )  as inntekt
            FROM  vedtak vedt
            WHERE vedt.sak_id = :sakId
            AND   vedt.rettighetkode in ('DAGO','PERM','FISK','LONN')
            AND   vedt.vedtaktypekode IN ('O','E','G')
            AND   vedt.vedtakstatuskode = 'IVERK'
            AND   vedt.utfallkode = 'JA'
            AND   SYSDATE BETWEEN vedt.fra_dato AND NVL( vedt.til_dato, SYSDATE )
            """.trimIndent(),
            mapOf("sakId" to sakId),
        ) { row ->
            row.string("inntekt")
        }.firstOrNull()?.let {
            logger.info { "Inntekt json for sakId $sakId: $it" }
            val inntekt = objectMapper.readValue(it, Inntekt::class.java)
            logger.info { "Inntekt for sakId $sakId: $inntekt" }
            return inntekt
        }
    }

    override fun hentDeks(sakId: Int): List<ArenaSakMigrering.ArenaRetttighetstypeMigrering> =
        select(
            // language=oracle
            """
            SELECT     'ERDEKS'         AS kolonne
                     , rettighetkode
                     , mod_dato
                FROM   vedtak vedt
                WHERE  vedt.sak_id = :sakId
                AND    vedt.rettighetkode = 'DEKS'
                AND    vedt.utfallkode = 'JA'
                AND    SYSDATE BETWEEN vedt.fra_dato AND NVL( vedt.til_dato, SYSDATE )
                AND    vedt.vedtaktypekode IN ('O','E','G')
                AND    vedt.vedtakstatuskode = 'IVERK'
                AND    EXISTS ( SELECT 1 
                                FROM   vedtak vedt2 
                                WHERE  vedt2.sak_id = vedt.sak_id
                                AND    vedt2.rettighetkode IN ('DAGO','PERM','FISK','LONN')
                                AND    vedt2.vedtakstatuskode = 'IVERK'
                                AND    vedt2.utfallkode = 'JA'
                                AND    vedt2.vedtaktypekode IN ('O','E','G')
                                AND    SYSDATE BETWEEN vedt2.fra_dato AND NVL( vedt2.til_dato, SYSDATE )
                                AND    vedt2.aktfasekode='EOS'
                             )
            """.trimIndent(),
            mapOf("sakId" to sakId),
        ) { row ->
            ArenaSakMigrering.ArenaRetttighetstypeMigrering(
                kode = row.string("kolonne"),
                verdi = row.string("rettighetkode"),
                gyldigFra = row.localDate("mod_dato"),
            )
        }

    override fun hentAktfase(sakId: Int): List<ArenaSakMigrering.ArenaAktfaseMigrering> =
        select(
            // language=oracle
            """
            SELECT     'AKTFASE'             AS kolonne
                     , vedt.aktfasekode      AS verdi
                     , vedt.mod_dato         AS mod_dato
                FROM   vedtak vedt
                WHERE  vedt.sak_id = :sakId
                AND    vedt.rettighetkode IN ('DAGO','PERM','FISK','LONN')
                AND    vedt.utfallkode = 'JA'
                AND    vedt.vedtaktypekode IN ('O','E','G')
                AND    vedt.vedtakstatuskode IN ('IVERK')
                AND    SYSDATE BETWEEN vedt.fra_dato AND NVL( vedt.til_dato, SYSDATE )
            """.trimIndent(),
            mapOf("sakId" to sakId),
        ) { row ->
            ArenaSakMigrering.ArenaAktfaseMigrering(
                kode = row.string("kolonne"),
                verdi = row.string("verdi"),
                gyldigFra = row.localDate("mod_dato"),
            )
        }

    override fun hentGrunnbelop(migreringTidspunkt: LocalDateTime): List<ArenaSakMigrering.ArenaSatsMigrering> =
        select(
            // language=oracle
            """
            SELECT     'GRUNNBELOP'          AS kolonne
                     , sats.belop            AS verdi
                     , sats.dato_fra         AS dato_fra
                FROM   sats
                WHERE  sats.satskode = 'G'
                AND    :migreringTidspunkt BETWEEN sats.dato_fra AND NVL( sats.dato_til, :migreringTidspunkt )
            """.trimIndent(),
            mapOf("migreringTidspunkt" to migreringTidspunkt),
        ) { row ->
            ArenaSakMigrering.ArenaSatsMigrering(
                kode = row.string("kolonne"),
                verdi = row.string("verdi"),
                gyldigFra = row.localDate("dato_fra"),
            )
        }

    override fun hentSisteForbruksdato(sakId: Int): List<ArenaSakMigrering.ArenaForbruksdatoMigrering> =
        select(
            // language=oracle
            """
            SELECT 'SISTEFORBRUKSDATO'  AS kolonne
                 , fra_dato + siste_dag AS verdi
                 , mod_dato
            FROM (
                   SELECT fra_dato
                        , mod_dato
                        , MAX(dag) siste_dag
                   FROM (
                          SELECT ROWNUM - 1 dag
                               , belo.dagsbelop
                               , belo.ubg_dato_fra fra_dato
                               , belo.mod_dato
                          FROM   sak
                          JOIN   vedtak vedt ON vedt.sak_id = sak.sak_id
                          JOIN   meldekort meko ON meko.person_id = vedt.person_id
                          JOIN   belop_pr_dag belo ON belo.vedtak_id = vedt.vedtak_id AND belo.meldekort_id = meko.meldekort_id
                          WHERE  sak.sak_id = :sakId
                          AND    vedt.rettighetkode IN ('DAGO', 'PERM', 'FISK', 'LONN')
                          AND    vedt.vedtaktypekode IN ('O', 'E', 'G')
                          AND    vedt.utfallkode = 'JA'
                          AND    vedt.vedtakstatuskode = 'IVERK'
                          AND    vedt.fra_dato <= SYSDATE
                          AND    vedt.fra_dato <= NVL(vedt.til_dato, vedt.fra_dato)
                          AND    meko.beregningstatuskode = 'FERDI'
                          AND    TO_CHAR(meko.aar)||meko.periodekode = (
                                   SELECT MAX(TO_CHAR(meko2.aar)||meko2.periodekode) periode
                                   FROM   meldekort meko2
                                   WHERE  meko2.person_id = meko.person_id
                                   AND    meko2.beregningstatuskode = 'FERDI'
                                   AND    EXISTS(
                                            SELECT 1
                                            FROM   postering
                                            WHERE  vedtak_id = vedt.vedtak_id
                                            AND    meldekort_id = meko2.meldekort_id
                                          )
                                 )
                          ORDER BY belo.belop_pr_dag_id
                       )
                   WHERE  dagsbelop > 0
                   GROUP BY fra_dato, mod_dato
                 )
            """.trimIndent(),
            mapOf("sakId" to sakId),
        ) { row ->
            ArenaSakMigrering.ArenaForbruksdatoMigrering(
                kode = row.string("kolonne"),
                verdi = row.localDate("verdi"),
                gyldigFra = row.localDate("mod_dato"),
            )
        }

    override fun hentMigreringsutvalg(
        sakId: Int?,
        antall: Int?,
        dev: Boolean,
    ): List<ArenaMigreringsutvalg> =
        if (dev) {
            hentMigreringsutvalgForDev(sakId, antall, true)
        } else {
            hentMigreringsutvalgForProd(sakId, antall)
        }

    private fun hentMigreringsutvalgForProd(
        sakId: Int?,
        antall: Int?,
    ): List<ArenaMigreringsutvalg> =
        select(
            // language=oracle
            """
            SELECT sak_id
                 , TRUNC(SYSDATE, 'IW') migrering_dato
                 , objekt_id person_id
            FROM   sak
            WHERE  sak_id IN (
              15640789,15658914,15127481,16017022,15986171,16063798,15942256,15559010,15506493,15736614
             ,15131323,15872853,16003675,15225550,15915056,15495453,15800569,15615495,15480638,16055211
             ,15892293,15323571,15914938,15939963,15910757,15965983,15531798,15598046,15618041,15942566
             ,15400918,15408143,15584219,15149204,15732150,16001868,15902534,15027890,16034101,15619899
             ,15476610,15621960,16004415,15860114,15305321,15429037,15054941,16008072,15817661,15461053
            )
            """.trimIndent(),
        ) { row ->
            ArenaMigreringsutvalg(
                sakId = row.int("sak_id"),
                personId = row.int("person_id"),
                migreringsDato = row.localDate("migrering_dato"),
            )
        }

    fun hentMigreringsutvalgForDev(
        sakId: Int?,
        antall: Int?,
        dev: Boolean,
    ): List<ArenaMigreringsutvalg> {
        val sakFilter = if (sakId != null) "AND sak.sak_id = :sakId" else ""
        val parametere =
            buildMap {
                if (sakId != null) put("sakId", sakId)
                put("antall", antall ?: 50)
            }
        val devFilter =
            if (dev) {
                ""
            } else {
                """
                AND    EXISTS(                         -- 25
                        SELECT 1
                        FROM   postering
                        WHERE  vedtak_id = vedt.vedtak_id
                        AND    meldekort_id = meko2.meldekort_id
                        )            
                """.trimIndent()
            }

        return select(
            // language=oracle
            """
            SELECT sak.sak_id
                 , mepe.dato_fra migrering_dato
                 , pers.person_id
            FROM   sak 
            JOIN   vedtak vedt ON vedt.sak_id = sak.sak_id
            JOIN   person pers ON pers.person_id = vedt.person_id
            JOIN   meldekort meko ON meko.person_id = pers.person_id
            JOIN   meldekortperiode mepe ON mepe.aar = meko.aar AND mepe.periodekode = meko.periodekode
            WHERE  sak.sakskode = 'DAGP'
            $sakFilter
            AND    sak.sakstatuskode = 'AKTIV'
            AND    pers.formidlingsgruppekode = 'ARBS'      -- 1
            AND    pers.status_dnr = 'N'                    -- 9
            AND    pers.landkode_statsborger = 'NO'         -- 26
            AND    vedt.rettighetkode = 'DAGO'              -- 2, 10, 11, 12
            AND    vedt.vedtaktypekode IN ('O', 'E', 'G')   
            AND    vedt.utfallkode = 'JA'                   
            AND    vedt.vedtakstatuskode = 'IVERK'          
            AND    vedt.fra_dato <= SYSDATE                 -- 14
            AND    vedt.til_dato IS NULL                    -- 14
            AND    vedt.aktfasekode = 'IKKE'                -- 4, 5, 6, 7
            AND    TRUNC(SYSDATE, 'IW') = mepe.dato_fra
            AND    meko.beregningstatuskode = 'OPPRE'
            AND    meko.dato_innkommet IS NULL
            AND    NOT EXISTS(
                      SELECT NULL
                      FROM   meldekort
                      WHERE  person_id = meko.person_id
                      AND    aar = meko.aar
                      AND    periodekode = meko.periodekode
                      AND    meldekort_id != meko.meldekort_id
                   )
            AND    EXISTS(                                  -- 3, 24
                     SELECT 1
                     FROM   meldekort meko2
                     JOIN   meldekortperiode mepe2 ON mepe2.aar = meko2.aar AND mepe2.periodekode = meko2.periodekode
                     WHERE  person_id = meko.person_id
                     AND    mepe2.dato_fra = mepe.dato_fra - 14
                     AND    meko2.beregningstatuskode = 'FERDI'
                     $devFilter
                   )
            AND    NOT EXISTS(                              -- 15
                      SELECT NULL
                      FROM   vedtakfakta
                      WHERE  vedtak_id = vedt.vedtak_id
                      AND    vedtakfaktakode IN ('VERNP3AV12', 'BERREGEL')
                      AND    vedtakverdi IN ('J', 'VERNEPLIKT')
                   )
            AND    NOT EXISTS(                              -- 19
                      SELECT NULL
                      FROM   vedtak vedt2
                      JOIN   vedtakfakta sank ON sank.vedtak_id = vedt2.vedtak_id AND sank.vedtakfaktakode = 'SANKLENGDE'
                      WHERE  vedt2.vedtak_id_relatert = vedt.vedtak_id
                      AND    vedt2.vedtaktypekode IN ('F', 'T', 'N')
                      AND    sank.vedtakverdi > 0
                   )
            AND    NOT EXISTS(                              -- 22
                      SELECT NULL
                      FROM   vedtakfakta
                      WHERE  vedtak_id = vedt.vedtak_id
                      AND    vedtakfaktakode = 'SAM'
                      AND    vedtakverdi = 'J'
                   ) 
            AND    NOT EXISTS(                              -- 23
                      SELECT NULL
                      FROM   vedtakfakta
                      WHERE  vedtak_id = vedt.vedtak_id
                      AND    vedtakfaktakode IN ('BARNTILL', 'BARNMSTON', 'BARNUSTON')
                      AND    vedtakverdi > 0
                   ) 
            AND    NOT EXISTS(                              -- 20
                      SELECT NULL
                      FROM   vilkaarvurdering
                      WHERE  vedtak_id = vedt.vedtak_id
                      AND    vilkaarkode IN ('OATVIST', 'PATVIST')
                      AND    vilkaarstatuskode = 'N'
                   )
            AND    NOT EXISTS(                              -- 16, 17
                     SELECT NULL
                     FROM   sak sak2
                     WHERE  sak2.tabellnavnalias = 'PERS'
                     AND    sak2.objekt_id = vedt.person_id
                     AND    sak2.sakskode IN ('DAGP', 'KLAN', 'FEILUTBE')
                     AND    sak2.sak_id != vedt.sak_id
                     AND    EXISTS(
                              SELECT 1
                              FROM   vedtak
                              WHERE  sak_id = sak2.sak_id
                            )
                   )
            AND    NOT EXISTS(                              -- 8
                     SELECT NULL
                     FROM   vedtak
                     WHERE  person_id = vedt.person_id
                     AND    sak_id = vedt.sak_id
                     AND    rettighetkode IN ('DAGO', 'PERM', 'FISK', 'LONN')
                     AND    vedtak_id != vedt.vedtak_id
                     AND    aktfasekode != vedt.aktfasekode
                   )
            AND    NOT EXISTS(                              -- 13
                     SELECT NULL
                     FROM   vedtak
                     WHERE  person_id = vedt.person_id
                     AND    sak_id = vedt.sak_id
                     AND    rettighetkode IN ('DAGO', 'PERM', 'FISK', 'LONN')
                     AND    vedtak_id != vedt.vedtak_id
                     AND    rettighetkode != vedt.rettighetkode
                   )
            AND    NOT EXISTS(                              -- 18
                     SELECT NULL
                     FROM   vedtak
                     WHERE  person_id = vedt.person_id
                     AND    sak_id = vedt.sak_id
                     AND    rettighetkode = 'DEKS'
                     AND    vedtaktypekode IN ('O', 'E', 'G')
                     AND    utfallkode = 'JA'
                     AND    vedtakstatuskode = 'IVERK'
                   )
            AND    NOT EXISTS(                              -- 21 
                     SELECT NULL
                     FROM   vedtak vedt3
                     JOIN   vedtakfakta fsam ON fsam.vedtak_id = vedt3.vedtak_id AND fsam.vedtakverdi = 'UKESFSAM'
                     JOIN   vedtakfakta esam ON esam.vedtak_id = vedt3.vedtak_id AND esam.vedtakverdi = 'UKES'
                     AND    fsam.vedtakverdi != esam.vedtakverdi
                   )
            AND    ROWNUM <= :antall
            """.trimIndent(),
            parametere,
        ) { row ->
            ArenaMigreringsutvalg(
                sakId = row.int("sak_id"),
                personId = row.int("person_id"),
                migreringsDato = row.localDate("migrering_dato"),
            )
        }
        /*
             1. Registrert som arbeidssøker
             2. Har ordinære dagpenger
             3. Siste meldekort er levert og beregnet/utbetalt
             4. Ikke spesifisert aktivitetsfase
             5. Har aktivitetsfase Etablering
             6. Har aktivitetsfase Utdanning
             7. Har aktivitetsfase EØS opphold
             8. Har hatt endring i aktivitetsfase
             9. Har d-nummer
            10. Er under permittering
            11. Er under permittering fiskeindustrien
            12. Har lønnsgaranti
            13. Har hatt endring i rettighetstype
            14. Har avsluttende løpende vedtak
            15. Gjelder verneplikt
            16. Har hatt flere løpende dagpengesaker
            17. Har hatt feilutbetaling
            18. Har eksport av dagpenger
            19. Har sanksjon
            20. Er rammet av streik
            21. Har registrert andre økonomiske ytelser (innenfor og utenfor Folketrygden)
            22. Har samordnet med andre økonomiske ytelser
            23. Har barn(etillegg)
            24. Har levert forrige meldekort for sent
            25. Har jobbet mer enn 50% på forrige meldekort
            26. Er ikke norsk statsborger
         */
    }
}
