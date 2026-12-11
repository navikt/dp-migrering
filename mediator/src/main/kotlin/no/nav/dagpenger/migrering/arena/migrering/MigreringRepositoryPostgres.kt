package no.nav.dagpenger.migrering.arena.migrering

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers.toUUID
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageProblems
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
        databaseSession.session { session ->
            session.run(
                action =
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            INSERT INTO migrering (migrering_id, ident, sak_id, initiert_av, opprettet, migrering_tidspunkt, status, simulering)
                            VALUES (:migrering_id, :ident, :sak_id, :initiert_av, :opprettet, :migrering_tidspunkt, :status, :simulering)
                            """.trimIndent(),
                        paramMap =
                            mapOf(
                                "migrering_id" to message.migreringId,
                                "ident" to message.ident,
                                "sak_id" to message.sakId,
                                "initiert_av" to message.initiertAv,
                                "opprettet" to message.opprettet,
                                "migrering_tidspunkt" to message.migreringTidspunkt,
                                "status" to message.status.name,
                                "simulering" to message.simulering,
                            ),
                    ).asUpdate,
            )
        }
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
                ).map { row ->
                    Migrering(
                        migreringId = row.uuid("migrering_id"),
                        ident = row.string("ident"),
                        sakId = row.int("sak_id"),
                        initiertAv = row.string("initiert_av"),
                        opprettet = row.localDateTime("opprettet"),
                        migreringTidspunkt = row.localDate("migrering_tidspunkt"),
                        status =
                            row.stringOrNull("status")?.let { Migrering.Status.valueOf(it) }
                                ?: Migrering.Status.Ukjent,
                        simulering = row.boolean("simulering"),
                    )
                }.asSingle,
            )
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
                        WHERE h.migrering_id = :migrering_id AND h.id > :last_event_id
                        ORDER BY h.id, h.tidspunkt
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

    override fun lagreMigreringMelding(
        melding: JsonMessage,
        ident: String,
        migreringId: UUID,
    ) {
        databaseSession.session { session ->
            session.run(
                action =
                    queryOf(
                        //language=postgresql
                        statement =
                            """
                            INSERT INTO migrering_melding (melding_id, migrering_id, ident, melding)
                            VALUES (:melding_id, :migrering_id, :ident, CAST(:melding AS jsonb))
                            ON CONFLICT (melding_id) DO NOTHING
                            """.trimIndent(),
                        paramMap =
                            mapOf(
                                "melding_id" to melding.id.toUUID(),
                                "migrering_id" to migreringId,
                                "ident" to ident,
                                "melding" to melding.toJson(),
                            ),
                    ).asUpdate,
            )
        }
    }

    override fun hentMigreringMelding(meldingId: UUID): Pair<String, JsonMessage>? =
        databaseSession.session { session ->
            session.run(
                queryOf(
                    //language=postgresql
                    statement =
                        """
                        SELECT melding, ident
                        FROM migrering_melding
                        WHERE melding_id = :melding_id
                        """.trimIndent(),
                    paramMap = mapOf("melding_id" to meldingId),
                ).map { row ->
                    val meldingJson = row.string("melding")
                    val ident = row.string("ident")
                    ident to JsonMessage(meldingJson, MessageProblems(meldingJson))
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
                ).map { row ->
                    Migrering(
                        migreringId = row.uuid("migrering_id"),
                        ident = row.string("ident"),
                        sakId = row.int("sak_id"),
                        initiertAv = row.string("initiert_av"),
                        opprettet = row.localDateTime("opprettet"),
                        migreringTidspunkt = row.localDate("migrering_tidspunkt"),
                        status =
                            row.stringOrNull("status")?.let { Migrering.Status.valueOf(it) }
                                ?: Migrering.Status.Ukjent,
                        simulering = row.boolean("simulering"),
                    )
                }.asList,
            )
        }
}
