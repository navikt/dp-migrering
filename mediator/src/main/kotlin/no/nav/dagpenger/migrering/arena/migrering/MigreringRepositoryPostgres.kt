package no.nav.dagpenger.migrering.arena.migrering

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers.toUUID
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageProblems
import kotliquery.Row
import kotliquery.Session
import kotliquery.TransactionalSession
import kotliquery.queryOf
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysning
import no.nav.dagpenger.migrering.db.DatabaseSession
import no.nav.dagpenger.migrering.objectMapper
import org.postgresql.util.PGobject
import tools.jackson.databind.exc.MismatchedInputException
import java.time.LocalDateTime
import java.util.UUID
import kotlin.reflect.KClass

internal const val MIGRERING_STATUS_ENDRET = "migrering_status_endret"

class MigreringRepositoryPostgres(
    val databaseSession: DatabaseSession,
) : MigreringRepository {
    override fun lagreMigrering(message: Migrering) {
        databaseSession.session { it.settInnMigrering(message, bulkMigreringId = null) }
    }

    override fun lagreBulkMigrering(bulkMigrering: BulkMigrering) {
        databaseSession.transaction {
            session.run(
                queryOf(
                    //language=postgresql
                    statement =
                        """
                        INSERT INTO migrering_bulk (bulk_migrering_id, opprettet, simulering, initiert_av)
                        VALUES (:bulk_migrering_id, :opprettet, :simulering, :initiert_av)
                        """.trimIndent(),
                    paramMap =
                        mapOf(
                            "bulk_migrering_id" to bulkMigrering.id,
                            "opprettet" to bulkMigrering.opprettet,
                            "simulering" to bulkMigrering.simulering,
                            "initiert_av" to bulkMigrering.initiertAv,
                        ),
                ).asUpdate,
            )
            bulkMigrering.migreringer.forEach { session.settInnMigrering(it, bulkMigrering.id) }
        }
    }

    private fun Session.settInnMigrering(
        migrering: Migrering,
        bulkMigreringId: UUID?,
    ) {
        run(
            queryOf(
                //language=postgresql
                statement =
                    """
                    INSERT INTO migrering (
                        migrering_id, ident, person_id, sak_id, initiert_av, opprettet,
                        migrering_tidspunkt, status, simulering, bulk_migrering_id
                    )
                    VALUES (
                        :migrering_id, :ident, :person_id, :sak_id, :initiert_av, :opprettet,
                        :migrering_tidspunkt, :status, :simulering, :bulk_migrering_id
                    )
                    """.trimIndent(),
                paramMap =
                    mapOf(
                        "migrering_id" to migrering.migreringId,
                        "ident" to migrering.ident,
                        "person_id" to migrering.personId,
                        "sak_id" to migrering.sakId,
                        "initiert_av" to migrering.initiertAv,
                        "opprettet" to migrering.opprettet,
                        "migrering_tidspunkt" to migrering.migreringTidspunkt,
                        "status" to migrering.status.name,
                        "simulering" to migrering.simulering,
                        "bulk_migrering_id" to bulkMigreringId,
                    ),
            ).asUpdate,
        )
    }

    override fun hentMigrering(migreringId: UUID): Migrering? =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=postgresql
                    statement =
                        """
                        SELECT migrering_id,
                               ident,
                               person_id,
                               sak_id,
                               initiert_av,
                               opprettet,
                               migrering_tidspunkt,
                               status,
                               behandling_id,
                               simulering
                        FROM migrering
                        WHERE migrering_id = :migrering_id
                        """.trimIndent(),
                    paramMap = mapOf("migrering_id" to migreringId),
                ).map { it.tilMigrering() }.asSingle,
            )
        }

    override fun hentBulkMigreringer(limit: Int): List<BulkMigrering> {
        require(limit >= 0) { "limit kan ikke være negativ" }
        return databaseSession.session { session ->
            session
                .run(
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            SELECT b.bulk_migrering_id, b.opprettet AS bulk_opprettet,
                                   b.simulering AS bulk_simulering, b.initiert_av AS bulk_initiert_av,
                                   m.migrering_id, m.ident, m.person_id, m.sak_id, m.initiert_av, m.opprettet,
                                   m.migrering_tidspunkt, m.status, m.behandling_id, m.simulering
                            FROM (
                                SELECT bulk_migrering_id, opprettet, simulering, initiert_av
                                FROM migrering_bulk
                                ORDER BY opprettet DESC, bulk_migrering_id DESC
                                LIMIT :limit
                            ) b
                            LEFT JOIN migrering m ON m.bulk_migrering_id = b.bulk_migrering_id
                            ORDER BY b.opprettet DESC, b.bulk_migrering_id DESC, m.opprettet, m.migrering_id
                            """.trimIndent(),
                        paramMap = mapOf("limit" to limit),
                    ).map { row ->
                        val bulk =
                            BulkMigrering(
                                id = row.uuid("bulk_migrering_id"),
                                opprettet = row.localDateTime("bulk_opprettet"),
                                simulering = row.boolean("bulk_simulering"),
                                initiertAv = row.string("bulk_initiert_av"),
                                migreringer = emptyList(),
                            )
                        val migrering =
                            row.uuidOrNull("migrering_id")?.let {
                                row.tilMigrering().copy(behandlingId = row.uuidOrNull("behandling_id"))
                            }
                        bulk to migrering
                    }.asList,
                ).groupBy({ it.first }, { it.second })
                .map { (bulk, migreringer) -> bulk.copy(migreringer = migreringer.filterNotNull()) }
        }
    }

    override fun hentMigreringerForBulk(bulkMigreringId: UUID): List<Migrering> =
        databaseSession.session { session ->
            val rader =
                session.run(
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            SELECT m.migrering_id, m.ident, m.person_id, m.sak_id, m.initiert_av, m.opprettet,
                                   m.migrering_tidspunkt, m.status, m.behandling_id, m.simulering
                            FROM migrering_bulk b
                            LEFT JOIN migrering m ON m.bulk_migrering_id = b.bulk_migrering_id
                            WHERE b.bulk_migrering_id = :bulk_migrering_id
                            ORDER BY m.opprettet, m.migrering_id
                            """.trimIndent(),
                        paramMap = mapOf("bulk_migrering_id" to bulkMigreringId),
                    ).map { row ->
                        listOfNotNull(
                            row.uuidOrNull("migrering_id")?.let {
                                row.tilMigrering().copy(behandlingId = row.uuidOrNull("behandling_id"))
                            },
                        )
                    }.asList,
                )
            if (rader.isEmpty()) emptyList() else rader.flatten()
        }

    override fun purgeSimuleringMigreringer(olderThan: LocalDateTime): Int =
        databaseSession.session { session ->
            session.transaction { transaction ->
                val parametre = mapOf("older_than" to olderThan)
                val slettedeMigreringer =
                    transaction.run(
                        queryOf(
                            //language=postgresql
                            statement =
                                """
                                WITH utvalg AS (
                                    SELECT migrering_id
                                    FROM migrering
                                    WHERE simulering IS TRUE AND opprettet < :older_than
                                    ORDER BY migrering_id
                                    FOR UPDATE
                                ), slettede_opplysninger AS (
                                    DELETE FROM migrering_opplysninger o
                                    USING utvalg u
                                    WHERE o.migrering_id = u.migrering_id
                                ), slettede_hendelser AS (
                                    DELETE FROM migrering_hendelse h
                                    USING utvalg u
                                    WHERE h.migrering_id = u.migrering_id
                                    RETURNING h.melding_id
                                ), slettede_meldinger AS (
                                    DELETE FROM migrering_melding m
                                    WHERE m.melding_id IN (SELECT melding_id FROM slettede_hendelser)
                                       OR LOWER(COALESCE(m.melding ->> 'migreringId', m.melding #>> '{behandletHendelse,id}'))
                                           IN (SELECT CAST(migrering_id AS TEXT) FROM utvalg)
                                )
                                DELETE FROM migrering m
                                USING utvalg u
                                WHERE m.migrering_id = u.migrering_id
                                """.trimIndent(),
                            paramMap = parametre,
                        ).asUpdate,
                    )
                transaction.run(
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            DELETE FROM migrering_bulk b
                            WHERE b.simulering IS TRUE AND b.opprettet < :older_than
                              AND NOT EXISTS (
                                  SELECT 1 FROM migrering m WHERE m.bulk_migrering_id = b.bulk_migrering_id
                              )
                            """.trimIndent(),
                        paramMap = parametre,
                    ).asUpdate,
                )
                slettedeMigreringer
            }
        }

    override fun lagreOpplysninger(
        migreringId: UUID,
        opplysninger: List<Opplysning<*>>,
    ) {
        databaseSession.transaction {
            opplysninger.forEach { opplysning ->
                session.run(
                    action =
                        queryOf(
                            //language=postgresql
                            statement =
                                """
                                INSERT INTO migrering_opplysninger (migrering_id, opplysning_id, opplysning)
                                VALUES (:migrering_id, :opplysning_id, CAST(:opplysning AS jsonb))
                                ON CONFLICT (migrering_id, opplysning_id) DO UPDATE SET opplysning = CAST(:opplysning AS jsonb)
                                """.trimIndent(),
                            paramMap =
                                mapOf(
                                    "migrering_id" to migreringId,
                                    "opplysning_id" to opplysning.uuid,
                                    "opplysning" to objectMapper.writeValueAsString(opplysning),
                                ),
                        ).asUpdate,
                )
            }
        }
    }

    override fun <T : Any> hentOpplysning(
        migreringId: UUID,
        opplysningId: UUID,
        verdiType: KClass<T>,
    ): Opplysning<T>? =
        databaseSession.session { session ->
            val opplysningType =
                objectMapper.typeFactory.constructParametricType(
                    Opplysning::class.java,
                    verdiType.javaObjectType,
                )
            session.run(
                queryOf(
                    //language=postgresql
                    statement =
                        """
                        SELECT opplysning
                        FROM migrering_opplysninger
                        WHERE migrering_id = :migrering_id AND opplysning_id = :opplysning_id
                        """.trimIndent(),
                    paramMap = mapOf("migrering_id" to migreringId, "opplysning_id" to opplysningId),
                ).map { row ->
                    val opplysningJson = row.string("opplysning")
                    try {
                        objectMapper.readerFor(opplysningType).readValue<Opplysning<T>>(opplysningJson)
                    } catch (_: MismatchedInputException) {
                        // Jacksons feilmelding kan inneholde selve opplysningsverdien.
                        throw IllegalStateException(
                            "Opplysning $opplysningId har ugyldig verdi for ${verdiType.simpleName}",
                        )
                    }
                }.asSingle,
            )
        }

    override fun markereOpplysningerSomMigrert(
        migreringId: UUID,
        opplysninger: List<Opplysning<*>>,
    ) {
        databaseSession.transaction {
            opplysninger.forEach { opplysning ->
                session.run(
                    action =
                        queryOf(
                            //language=postgresql
                            statement =
                                """
                                UPDATE migrering_opplysninger
                                SET migrert = true, migrert_tidspunkt = NOW()
                                WHERE migrering_id = :migrering_id AND opplysning_id = :opplysning_id
                                """.trimIndent(),
                            paramMap =
                                mapOf(
                                    "migrering_id" to migreringId,
                                    "opplysning_id" to opplysning.uuid,
                                ),
                        ).asUpdate,
                )
            }
        }
    }

    override fun markereBehandlingOpprettet(
        migreringId: UUID,
        behandlingId: UUID,
    ) {
        databaseSession.session { session ->
            session.run(
                action =
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            UPDATE migrering
                            SET behandling_id = :behandling_id
                            WHERE migrering_id = :migrering_id
                            """.trimIndent(),
                        paramMap =
                            mapOf(
                                "migrering_id" to migreringId,
                                "behandling_id" to behandlingId,
                            ),
                    ).asUpdate,
            )
        }
    }

    override fun oppdatereMigreringStatus(
        migreringId: UUID,
        status: Migrering.Status,
    ) {
        databaseSession.session { session ->
            session.run(
                action =
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            WITH endret AS (
                                UPDATE migrering
                                SET status = :status
                                WHERE migrering_id = :migrering_id
                                  AND COALESCE(status, 'Ukjent') <> :status
                                RETURNING migrering_id, ident, status
                            )
                            INSERT INTO migrering_hendelse
                                (migrering_id, ident, melding_id, hendelse, data, tidspunkt, opprinnelse)
                            SELECT migrering_id, ident, gen_random_uuid(), :hendelse,
                                   jsonb_build_object('status', upper(status)), CURRENT_TIMESTAMP, 'Intern'
                            FROM endret
                            """.trimIndent(),
                        paramMap =
                            mapOf(
                                "migrering_id" to migreringId,
                                "status" to status.name,
                                "hendelse" to MIGRERING_STATUS_ENDRET,
                            ),
                    ).asUpdate,
            )
        }
    }

    override fun hentManglendeOpplysningerForMigrering(
        migreringId: UUID,
        opplysninger: List<UUID>,
    ): List<MigreringOpplysning> =
        databaseSession.session { session ->
            val opplysningerArray = session.connection.underlying.createArrayOf("uuid", opplysninger.toTypedArray())
            try {
                session.run(
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            SELECT opplysning, migrert, migrert_tidspunkt
                            FROM migrering_opplysninger
                            WHERE migrering_id = :migrering_id
                            AND (
                                opplysning_id = ANY(:opplysninger)
                                OR migrert IS TRUE
                            )
                            """.trimIndent(),
                        paramMap = mapOf("migrering_id" to migreringId, "opplysninger" to opplysningerArray),
                    ).map { row ->
                        val opplysningJson = row.string("opplysning")
                        MigreringOpplysning(
                            opplysning = objectMapper.readValue(opplysningJson, Opplysning::class.java),
                            migrert = row.boolean("migrert"),
                            migrertTidspunkt = row.localDateTimeOrNull("migrert_tidspunkt"),
                        )
                    }.asList,
                )
            } finally {
                opplysningerArray.free()
            }
        }

    override fun hentOpplysningerForMigrering(migreringId: UUID): List<MigreringOpplysning> =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=postgresql
                    statement =
                        """
                        SELECT opplysning, migrert, migrert_tidspunkt
                        FROM migrering_opplysninger
                        WHERE migrering_id = :migrering_id
                        """.trimIndent(),
                    paramMap = mapOf("migrering_id" to migreringId),
                ).map { row ->
                    val opplysningJson = row.string("opplysning")
                    MigreringOpplysning(
                        opplysning = objectMapper.readValue(opplysningJson, Opplysning::class.java),
                        migrert = row.boolean("migrert"),
                        migrertTidspunkt = row.localDateTimeOrNull("migrert_tidspunkt"),
                    )
                }.asList,
            )
        }

    override fun lagreMigreringHendelse(
        migreringId: UUID,
        meldingId: UUID,
        hendelse: String,
        ident: String,
        jsonData: String,
        opprinnelse: String,
        tidspunkt: LocalDateTime,
    ) {
        databaseSession.session { session ->
            session.transaction { transactionalSession: TransactionalSession ->
                // Lås før sekvens-ID tildeles, slik at samtidige skriv for samme migrering committes i ID-rekkefølge.
                transactionalSession.run(
                    queryOf(
                        "SELECT migrering_id FROM migrering WHERE migrering_id = :migrering_id FOR UPDATE",
                        mapOf("migrering_id" to migreringId),
                    ).map { it.uuid("migrering_id") }.asSingle,
                )
                transactionalSession.run(
                    queryOf(
                        //language=PostgreSQL
                        statement =
                            """
                            INSERT INTO migrering_hendelse
                                (ident, melding_id, migrering_id, hendelse, data, tidspunkt, opprinnelse)
                            VALUES
                                (:ident, :melding_id, :migrering_id, :hendelse, :data, :tidspunkt, :opprinnelse)
                                ON CONFLICT DO NOTHING 
                            """.trimIndent(),
                        paramMap =
                            mapOf(
                                "ident" to ident,
                                "melding_id" to meldingId,
                                "migrering_id" to migreringId,
                                "hendelse" to hendelse,
                                "opprinnelse" to opprinnelse,
                                "tidspunkt" to tidspunkt,
                                "data" to
                                    PGobject().apply {
                                        type = "json"
                                        value = jsonData
                                    },
                            ),
                    ).asUpdate,
                )
            }
        }
    }

    override fun hentMigreringHendels(id: Long): MigreringHendelse? =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=PostgreSQL
                    statement =
                        """
                        SELECT h.id, h.ident, h.melding_id, h.migrering_id, h.hendelse, h.data, h.tidspunkt, h.opprinnelse,
                               m.sak_id, m.initiert_av
                        FROM migrering_hendelse h
                        JOIN migrering m ON m.migrering_id = h.migrering_id
                        WHERE h.id = :id
                        """.trimIndent(),
                    paramMap = mapOf("id" to id),
                ).map { row ->
                    MigreringHendelse(
                        id = row.long("id"),
                        meldingId = row.uuid("melding_id"),
                        migreringId = row.uuid("migrering_id"),
                        hendelse = row.string("hendelse"),
                        sakId = row.int("sak_id"),
                        initiertAv = row.string("initiert_av"),
                        tidspunkt = row.localDateTime("tidspunkt"),
                        opprinnelse = row.string("opprinnelse"),
                        data = row.string("data"),
                        ident = row.string("ident"),
                    )
                }.asSingle,
            )
        }

    override fun migreringHendelser(
        migreringId: UUID,
        lastEventId: Long,
        limit: Int,
    ): List<MigreringHendelse> =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=PostgreSQL
                    statement =
                        """
                        SELECT h.id, h.ident, h.melding_id, h.migrering_id, h.hendelse, h.data, h.tidspunkt, h.opprinnelse,
                               m.sak_id, m.initiert_av
                        FROM migrering_hendelse h
                        JOIN migrering m ON m.migrering_id = h.migrering_id
                        WHERE h.migrering_id = :migrering_id
                          AND (
                            :last_event_id = 0
                            OR (h.tidspunkt, h.id) > (
                                SELECT c.tidspunkt, c.id
                                FROM migrering_hendelse c
                                WHERE c.migrering_id = :migrering_id AND c.id = :last_event_id
                            )
                          )
                        ORDER BY h.tidspunkt, h.id
                        LIMIT :limit
                        """.trimIndent(),
                    paramMap = mapOf("migrering_id" to migreringId, "last_event_id" to lastEventId, "limit" to limit),
                ).map { row ->
                    MigreringHendelse(
                        id = row.long("id"),
                        meldingId = row.uuid("melding_id"),
                        migreringId = row.uuid("migrering_id"),
                        hendelse = row.string("hendelse"),
                        sakId = row.int("sak_id"),
                        initiertAv = row.string("initiert_av"),
                        tidspunkt = row.localDateTime("tidspunkt"),
                        opprinnelse = row.string("opprinnelse"),
                        data = row.string("data"),
                        ident = row.string("ident"),
                    )
                }.asList,
            )
        }

    override fun lagreMigreringMelding(melding: JsonMessage) {
        databaseSession.session { session ->
            session.run(
                action =
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            INSERT INTO migrering_melding (melding_id, melding)
                            VALUES (:melding_id, CAST(:melding AS jsonb))
                            ON CONFLICT (melding_id) DO NOTHING
                            """.trimIndent(),
                        paramMap =
                            mapOf(
                                "melding_id" to melding.id.toUUID(),
                                "melding" to melding.toJson(),
                            ),
                    ).asUpdate,
            )
        }
    }

    override fun hentMigreringMelding(meldingId: UUID): JsonMessage? =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=postgresql
                    statement =
                        """
                        SELECT melding
                        FROM migrering_melding
                        WHERE melding_id = :melding_id
                        """.trimIndent(),
                    paramMap = mapOf("melding_id" to meldingId),
                ).map { row ->
                    val meldingJson = row.string("melding")
                    JsonMessage(meldingJson, MessageProblems(meldingJson))
                }.asSingle,
            )
        }

    override fun hentMigreringerForSak(sakId: Int): List<Migrering> =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=PostgreSQL
                    statement =
                        """
                        SELECT migrering_id,
                               ident,
                               person_id,
                               sak_id,
                               initiert_av,
                               opprettet,
                               migrering_tidspunkt,
                               simulering,
                               status
                        FROM migrering
                        WHERE sak_id = :sak_id
                        ORDER BY opprettet DESC
                        """.trimIndent(),
                    paramMap = mapOf("sak_id" to sakId),
                ).map { it.tilMigrering() }.asList,
            )
        }

    private fun Row.tilMigrering() =
        Migrering(
            migreringId = uuid("migrering_id"),
            ident = string("ident"),
            personId = int("person_id"),
            sakId = int("sak_id"),
            initiertAv = string("initiert_av"),
            opprettet = localDateTime("opprettet"),
            migreringTidspunkt = localDate("migrering_tidspunkt"),
            status = stringOrNull("status")?.let { Migrering.Status.valueOf(it) } ?: Migrering.Status.Ukjent,
            simulering = boolean("simulering"),
        )
}
