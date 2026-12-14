package no.nav.dagpenger.migrering.arena.migrering

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import no.dagpenger.stpeter.plugin.StPeterPlugin
import no.dagpenger.stpeter.plugin.objectMapper
import no.nav.dagpenger.arena.migrering.api.models.BulkMigreringRequest
import no.nav.dagpenger.arena.migrering.api.models.MigreringsutvalgResponse
import no.nav.dagpenger.arena.migrering.api.models.OpplysningProdusentResponse
import no.nav.dagpenger.arena.migrering.api.models.StartMigreringRequest
import no.nav.dagpenger.arena.migrering.api.models.StartMigreringResponse
import no.nav.dagpenger.arena.migrering.api.models.StartMigreringResponseStatus
import no.nav.dagpenger.migrering.api.FeatureNotEnabledException
import no.nav.dagpenger.migrering.api.oidcToken
import no.nav.dagpenger.migrering.api.sse.SseInnslag
import no.nav.dagpenger.migrering.api.sse.SseKilde
import no.nav.dagpenger.migrering.api.sse.opprettSseStream
import no.nav.dagpenger.migrering.api.sse.sseCursorEller
import no.nav.dagpenger.migrering.api.token
import no.nav.dagpenger.migrering.arena.innsyn.hentEllerAvvisVedIkkeFunnet
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysninger.produsenter
import no.nav.dagpenger.migrering.konfigurasjon.Feature
import no.nav.dagpenger.migrering.konfigurasjon.unleash
import java.util.UUID

internal fun Application.arenaMigreringApi(
    migreringMediator: MigreringMediator,
    stPeter: StPeterPlugin = StPeterPlugin(),
) {
    routing {
        route("/arena/migrering") {
            intercept(ApplicationCallPipeline.Call) {
                if (!unleash.isEnabled(Feature.START_MIGRERING.navn)) {
                    throw FeatureNotEnabledException(
                        message = "Feature for å starte migrering er deaktivert",
                    )
                }
            }
            swaggerUI(path = "openapi", swaggerFile = "arena-migrering-api.yaml", {
            })

            get { call.respond(HttpStatusCode.OK) }

            authenticate("azureAd") {
                post("/sak/{sakId}") {
                    val sakId = call.parameters["sakId"]?.toInt() ?: throw BadRequestException("SakId mangler")

                    val startMigreringRequest = call.receive<StartMigreringRequest>()
                    val migrering =
                        migreringMediator.startMigrering(
                            sakId = sakId,
                            initiertAv = call.oidcToken().navIdent(),
                            simulering = startMigreringRequest.simulering,
                        )
                    call.respond(
                        HttpStatusCode.Created,
                        StartMigreringResponse(
                            sakId = sakId,
                            migreringId = migrering.migreringId,
                            simulering = migrering.simulering,
                            initiertAv = migrering.initiertAv,
                            ident = migrering.ident,
                            migreringsTidspunkt = migrering.migreringTidspunkt,
                            opprettetTidspunkt = migrering.opprettet,
                        ),
                    )
                }

                post("/sak/bulk") {
                    val bulkMigreringRequest = call.receive<BulkMigreringRequest>()
                    val migreringer =
                        migreringMediator.startMigreringBulk(
                            sakId = bulkMigreringRequest.sakIdListe.toSet(),
                            initiertAv = call.oidcToken().navIdent(),
                            simulering = bulkMigreringRequest.simulering,
                        )
                    call.respond(
                        HttpStatusCode.Created,
                        migreringer.map {
                            StartMigreringResponse(
                                sakId = it.sakId,
                                migreringId = it.migreringId,
                                simulering = it.simulering,
                                initiertAv = it.initiertAv,
                                ident = it.ident,
                                migreringsTidspunkt = it.migreringTidspunkt,
                                opprettetTidspunkt = it.opprettet,
                                status =
                                    when (it.status) {
                                        Migrering.Status.Startet -> StartMigreringResponseStatus.STARTET
                                        Migrering.Status.Bekreftet -> StartMigreringResponseStatus.BEKREFTET
                                        Migrering.Status.Avbrutt -> StartMigreringResponseStatus.AVBRUTT
                                        Migrering.Status.Ukjent -> StartMigreringResponseStatus.UKJENT
                                    },
                            )
                        },
                    )
                }

                get("/{migreringId}") {
                    val migreringId =
                        try {
                            UUID.fromString(call.parameters["migreringId"])
                        } catch (_: IllegalArgumentException) {
                            throw BadRequestException("Ugyldig migreringId")
                        }
                    val migrering =
                        withContext(Dispatchers.IO) {
                            call.hentEllerAvvisVedIkkeFunnet {
                                migreringMediator.hentMigrering(migreringId)
                                    ?: throw NotFoundException("Migrering finnes ikke")
                            }
                        }

                    stPeter.vedTilgangTilPerson(
                        ident = migrering.ident,
                        token = call.token(),
                        originRoute = "/arena/migrering/{migreringId}",
                    ) {
                        call.respond(
                            HttpStatusCode.OK,
                            StartMigreringResponse(
                                sakId = migrering.sakId,
                                migreringId = migrering.migreringId,
                                simulering = migrering.simulering,
                                initiertAv = migrering.initiertAv,
                                ident = migrering.ident,
                                migreringsTidspunkt = migrering.migreringTidspunkt,
                                opprettetTidspunkt = migrering.opprettet,
                                status =
                                    when (migrering.status) {
                                        Migrering.Status.Startet -> StartMigreringResponseStatus.STARTET
                                        Migrering.Status.Bekreftet -> StartMigreringResponseStatus.BEKREFTET
                                        Migrering.Status.Avbrutt -> StartMigreringResponseStatus.AVBRUTT
                                        Migrering.Status.Ukjent -> StartMigreringResponseStatus.UKJENT
                                    },
                            ),
                        )
                    }
                }

                get("/{migreringId}/oppdateringer") {
                    val migreringId =
                        try {
                            UUID.fromString(call.parameters["migreringId"])
                        } catch (_: IllegalArgumentException) {
                            throw BadRequestException("Ugyldig migreringId")
                        }
                    val cursor = call.sseCursorEller { 0 }
                    val migrering =
                        withContext(Dispatchers.IO) {
                            call.hentEllerAvvisVedIkkeFunnet {
                                migreringMediator.hentMigrering(migreringId)
                                    ?: throw NotFoundException("Migrering finnes ikke")
                            }
                        }
                    val token = call.oidcToken()
                    stPeter.vedTilgangTilPerson(
                        ident = migrering.ident,
                        token = call.token(),
                        originRoute = "/arena/migrering/{migreringId}/oppdateringer",
                    ) {
                        call.opprettSseStream(
                            kilde =
                                SseKilde(
                                    defaultCursor = { cursor },
                                    hentInnslag = { lastEventId ->
                                        migreringMediator
                                            .hentOppdateringer(migreringId, lastEventId, limit = 1)
                                            .map {
                                                val statusEndret = it.hendelse == MIGRERING_STATUS_ENDRET
                                                SseInnslag(
                                                    id = it.id,
                                                    event = if (statusEndret) MIGRERING_STATUS_ENDRET else "message",
                                                    data =
                                                        objectMapper.writeValueAsString(
                                                            buildMap {
                                                                put("id", it.id)
                                                                put("hendelse", it.hendelse)
                                                                put("tidspunkt", it.tidspunkt)
                                                                put("opprinnelse", it.opprinnelse)
                                                                if (statusEndret) {
                                                                    put(
                                                                        "status",
                                                                        objectMapper
                                                                            .readTree(it.data)
                                                                            .required("status"),
                                                                    )
                                                                }
                                                            },
                                                        ),
                                                )
                                            }
                                    },
                                ),
                            erAutentisert = token::isNotExpired,
                        )
                    }
                }

                get("/hendelse/{hendelseId}") {
                    val hendelseId =
                        try {
                            call.parameters["hendelseId"]?.toLong()
                        } catch (_: NumberFormatException) {
                            throw BadRequestException("Ugyldig hendelseId")
                        }
                            ?: throw BadRequestException("HendelseId mangler")

                    val (ident, migreringHendelse) =
                        withContext(Dispatchers.IO) {
                            call.hentEllerAvvisVedIkkeFunnet {
                                migreringMediator.hentMigreringHendelse(hendelseId)
                                    ?: throw NotFoundException("Migrering hendelse finnes ikke")
                            }
                        }

                    stPeter.vedTilgangTilPerson(
                        ident = ident,
                        token = call.token(),
                        originRoute = "/arena/migrering/hendelse/{hendelseId}",
                    ) {
                        call.respond(
                            HttpStatusCode.OK,
                            migreringHendelse,
                        )
                    }
                }

                get("/melding/{meldingId}/raw") {
                    val meldingId =
                        try {
                            call.parameters["meldingId"]?.let { UUID.fromString(it) }
                        } catch (_: IllegalArgumentException) {
                            throw BadRequestException("Ugyldig meldingId")
                        }
                            ?: throw BadRequestException("MeldingId mangler")

                    val migreringMelding =
                        withContext(Dispatchers.IO) {
                            call.hentEllerAvvisVedIkkeFunnet {
                                migreringMediator.hentMigreringMelding(meldingId)
                                    ?: throw NotFoundException("Migrering melding finnes ikke")
                            }
                        }

                    call.respond(
                        HttpStatusCode.OK,
                        migreringMelding.toJson(),
                    )
                }

                get("/sak/{sakId}") {
                    val sakId = call.parameters["sakId"]?.toInt() ?: throw BadRequestException("SakId mangler")

                    val migreringer =
                        withContext(Dispatchers.IO) {
                            migreringMediator.hentMigreringerForSak(sakId)
                        }

                    if (migreringer.isEmpty()) {
                        call.respond(HttpStatusCode.OK, emptyList<StartMigreringResponse>())
                        return@get
                    }

                    stPeter.vedTilgangTilPerson(
                        ident = migreringer.first().ident,
                        token = call.token(),
                        originRoute = "/arena/migrering/sak/{sakId}",
                    ) {
                        call.respond(
                            HttpStatusCode.OK,
                            migreringer.map {
                                StartMigreringResponse(
                                    migreringId = it.migreringId,
                                    sakId = it.sakId,
                                    ident = it.ident,
                                    initiertAv = it.initiertAv,
                                    simulering = it.simulering,
                                    migreringsTidspunkt = it.migreringTidspunkt,
                                    opprettetTidspunkt = it.opprettet,
                                    status =
                                        when (it.status) {
                                            Migrering.Status.Startet -> StartMigreringResponseStatus.STARTET
                                            Migrering.Status.Bekreftet -> StartMigreringResponseStatus.BEKREFTET
                                            Migrering.Status.Avbrutt -> StartMigreringResponseStatus.AVBRUTT
                                            Migrering.Status.Ukjent -> StartMigreringResponseStatus.UKJENT
                                        },
                                )
                            },
                        )
                    }
                }

                get("/sak/{sakId}/utvalg") {
                    val sakId = call.parameters["sakId"]?.toInt() ?: throw BadRequestException("SakId mangler")

                    val migreringsutvalg =
                        withContext(Dispatchers.IO) {
                            migreringMediator.hentMigreringsutvalgForSak(sakId)
                        }

                    call.respond(
                        HttpStatusCode.OK,
                        MigreringsutvalgResponse(
                            sakId = sakId,
                            personId = migreringsutvalg?.personId,
                            kanMigreres = migreringsutvalg != null,
                            migreringsTidspunkt = migreringsutvalg?.migreringsDato,
                        ),
                    )
                }

                get("/sak/utvalg") {
                    val antall = call.request.queryParameters["limit"]?.toIntOrNull() ?: 100
                    withContext(Dispatchers.IO) {
                        migreringMediator.hentMigreringsutvalg(antall)
                    }.let { migreringsutvalg ->
                        call.respond(
                            HttpStatusCode.OK,
                            migreringsutvalg.map {
                                MigreringsutvalgResponse(
                                    sakId = it.sakId,
                                    personId = it.personId,
                                    kanMigreres = true,
                                    migreringsTidspunkt = it.migreringsDato,
                                )
                            },
                        )
                    }
                }

                get("/opplysning-produsent") {
                    call.respond(
                        HttpStatusCode.OK,
                        produsenter.map {
                            OpplysningProdusentResponse(
                                uuid = it.opplysningsId,
                                navn = it.opplysningsNavn,
                                verdiType = it.verdiType.simpleName ?: "Ukjent",
                                datatype = it.datatype.navn,
                                aktiv = it.aktiv,
                                rolle = it.rolle.name,
                                status = it.status.name,
                            )
                        },
                    )
                }
            }
        }
    }
}
