package no.nav.dagpenger.migrering.arena.migrering

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageContext
import com.github.navikt.tbd_libs.rapids_and_rivers_api.RapidsConnection
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.withLoggingContext
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.context.Context
import io.opentelemetry.extension.kotlin.asContextElement
import io.opentelemetry.instrumentation.annotations.WithSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import no.nav.dagpenger.arena.migrering.api.models.ArenaOpplysningVerdi
import no.nav.dagpenger.arena.migrering.api.models.BehandlingOpprettetHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.ForslagTilBehandlingsresultatHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.ManglendeOpplysningResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringAvbruttHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringBekreftetHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringManglendeOpplysningerHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringOpplysningerHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringSimuleringKontrollResultatHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringSimuleringResultatHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.MigreringStartetHendelseResponse
import no.nav.dagpenger.arena.migrering.api.models.OpplysningDatatype
import no.nav.dagpenger.arena.migrering.api.models.OpplysningKontrollResultatResponse
import no.nav.dagpenger.arena.migrering.api.models.OpplysningResponse
import no.nav.dagpenger.arena.migrering.api.models.TekstOpplysningVerdi
import no.nav.dagpenger.arena.migrering.api.models.TekstOpplysningVerdiDatatype
import no.nav.dagpenger.arena.migrering.api.models.TypetOpplysningResponse
import no.nav.dagpenger.arena.migrering.api.models.TypetOpplysningVerdi
import no.nav.dagpenger.behandling.api.models.OpplysningsverdiDTO
import no.nav.dagpenger.migrering.arena.migrering.meldinger.BehandlingOpprettetMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.ForslagTilBehandlingsresultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.KafkaMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringAvbruttMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringBekreftetMelding
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringManglendeOpplysningerMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringOpplysningerMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringSimuleringKontrollResultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringSimuleringResultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringStartetMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MottattMelding
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Datatype
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysning
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.OpplysningKontrollResultat
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysninger.aktiveProdusenter
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.BarnListe
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.tilInntekt
import no.nav.dagpenger.migrering.konfigurasjon.Configuration.isDev
import no.nav.dagpenger.migrering.objectMapper
import java.time.LocalDateTime
import java.util.UUID

class MigreringMediator(
    private val arenaMigreringRepository: ArenaMigreringRepository,
    private val migreringRepository: MigreringRepository,
    private val rapid: RapidsConnection,
    private val migreringsScope: CoroutineScope,
) {
    companion object {
        private val logger = KotlinLogging.logger {}

        private val tracer = GlobalOpenTelemetry.getTracer("arena-migrering")
    }

    @WithSpan("migrering.start")
    fun startMigrering(
        sakId: Int,
        initiertAv: String,
        simulering: Boolean,
    ): Migrering {
        val migrering = opprettMigrering(sakId, initiertAv, simulering)
        migreringRepository.lagreMigrering(migrering)
        startInnhentingAvOpplysninger(migrering)
        return migrering
    }

    @WithSpan("migrering.start-bulk")
    fun startMigreringBulk(
        sakId: Set<Int>,
        initiertAv: String,
        simulering: Boolean,
    ): BulkMigrering {
        val bulkMigrering =
            BulkMigrering(
                simulering = simulering,
                initiertAv = initiertAv,
                migreringer = sakId.map { opprettMigrering(it, initiertAv, simulering) },
            )
        migreringRepository.lagreBulkMigrering(bulkMigrering)
        bulkMigrering.migreringer.forEach(::startInnhentingAvOpplysninger)
        return bulkMigrering
    }

    private fun opprettMigrering(
        sakId: Int,
        initiertAv: String,
        simulering: Boolean,
    ): Migrering {
        val migreringsutvalg =
            hentMigreringsutvalgForSak(sakId) ?: throw IllegalStateException("Sak $sakId kan ikke migreres.")
        return Migrering(
            personId = migreringsutvalg.personId,
            sakId = sakId,
            ident = arenaMigreringRepository.hentIdentForSak(sakId),
            initiertAv = initiertAv,
            simulering = simulering,
            migreringTidspunkt = migreringsutvalg.migreringsDato,
        )
    }

    private fun startInnhentingAvOpplysninger(migrering: Migrering) {
        val feilhåndterer =
            CoroutineExceptionHandler { _, feil ->
                withLoggingContext("migreringId" to migrering.migreringId.toString()) {
                    logger.error { "Oppstart av migrering feilet: $feil" }
                }
            }

        migreringsScope.launch(Context.current().asContextElement() + feilhåndterer) {
            val opplysninger =
                hentOpplysningerForSak(
                    migrering.sakId,
                    migrering.initiertAv,
                    migrering.migreringTidspunkt.atStartOfDay(),
                )

            migreringRepository.lagreOpplysninger(
                migreringId = migrering.migreringId,
                opplysninger = opplysninger,
            )

            MigreringStartetMeldingV1.fra(migrering).publiser(context = rapid)
        }
    }

    @WithSpan("migrering.manglende_opplysninger")
    internal fun håndterManglendeOpplysninger(
        melding: MottattMelding<MigreringManglendeOpplysningerMeldingV1>,
        context: MessageContext,
    ) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Ekstern,
            migreringRepository = migreringRepository,
        )

        if (melding.hendelse == null) {
            logger.warn { "Mottatt melding med null hendelse" }
            return
        }

        val opplysninger =
            migreringRepository
                .hentManglendeOpplysningerForMigrering(
                    melding.hendelse.migreringId,
                    melding.hendelse.manglendeOpplysninger.map { it.uuid },
                ).map { it.opplysning }

        val opplysningsIderViHar = opplysninger.map { it.uuid }.toSet()
        val opplysningerViIkkeFinner =
            melding.hendelse.manglendeOpplysninger.filterNot { it.uuid in opplysningsIderViHar }
        val viHarIkkeAlleNodvendigeOpplysninger = opplysningerViIkkeFinner.isNotEmpty()

        if (viHarIkkeAlleNodvendigeOpplysninger) {
            MigreringAvbruttMeldingV1
                .fra(
                    melding.hendelse,
                    mapOf(
                        "kode" to "FINNER_IKKE_MANGLENDE_OPPLYSNINGER",
                        "beskrivelse" to opplysningerViIkkeFinner.joinToString { "${it.navn} (${it.uuid})" },
                    ),
                ).publiser(context)

            return
        }

        MigreringOpplysningerMeldingV1
            .fra(
                kilde = melding.hendelse,
                opplysninger = opplysninger,
            ).also {
                it.publiser(context)
                migreringRepository.markereOpplysningerSomMigrert(
                    migreringId = melding.hendelse.migreringId,
                    opplysninger = opplysninger,
                )
            }
    }

    @WithSpan("migrering.opplysninger")
    internal fun håndterOpplysninger(melding: MottattMelding<MigreringOpplysningerMeldingV1>) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Intern,
            migreringRepository = migreringRepository,
        )
    }

    @WithSpan("migrering.simulering_resultat")
    internal fun håndterSimuleringResultat(
        melding: MottattMelding<MigreringSimuleringResultatMeldingV1>,
        context: MessageContext,
    ) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Ekstern,
            migreringRepository = migreringRepository,
        )

        if (melding.hendelse == null) {
            logger.warn { "Mottatt melding med null hendelse" }
            return
        }

        melding.hendelse.kontroll(migreringRepository).also {
            logger.info {
                "Verifisert opplysninger (${it.ok.size}): ${
                    it.ok.map { verifisertResultat ->
                        verifisertResultat.navn
                    }
                }"
            }
            logger.warn {
                "Ikke verifisert opplysninger (${it.feilet.size}): ${
                    it.feilet.map { ikkeVerifisertResultat ->
                        ikkeVerifisertResultat.navn
                    }
                }"
            }
            it.publiser(context)
        }
    }

    @WithSpan("migrering.startet")
    internal fun håndterMigreringStartet(melding: MottattMelding<MigreringStartetMeldingV1>) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Ekstern,
            migreringRepository = migreringRepository,
        )
    }

    @WithSpan("migrering.avbrutt")
    internal fun håndterMigreringAvbrutt(melding: MottattMelding<MigreringAvbruttMeldingV1>) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Ekstern,
            migreringRepository = migreringRepository,
        )

        melding.hendelse?.let {
            migreringRepository.oppdatereMigreringStatus(
                migreringId = it.migreringId,
                status = Migrering.Status.Avbrutt,
            )
        }
    }

    @WithSpan("migrering.bekreftet")
    internal fun håndterMigreringBekreftet(melding: MottattMelding<MigreringBekreftetMelding>) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Intern,
            migreringRepository = migreringRepository,
        )

        melding.hendelse?.let {
            migreringRepository.oppdatereMigreringStatus(
                migreringId = it.migreringId,
                status = Migrering.Status.Bekreftet,
            )
        }
    }

    @WithSpan("migrering.behandling_opprettet")
    internal fun håndterBehandlingOpprettet(melding: MottattMelding<BehandlingOpprettetMeldingV1>) {
        melding.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Ekstern,
            migreringRepository = migreringRepository,
        )
        melding.hendelse?.let {
            migreringRepository.markereBehandlingOpprettet(it.migreringId, it.behandlingId)
        }
    }

    @WithSpan("migrering.forslag_til_behandlingsresultat")
    internal fun håndterForslagTilBehandlingsresultat(medling: MottattMelding<ForslagTilBehandlingsresultatMeldingV1>) {
        medling.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Ekstern,
            migreringRepository = migreringRepository,
        )
    }

    @WithSpan("migrering.simulering_kontroll_resultat")
    internal fun håndterSimuleringKontrollResultat(
        medling: MottattMelding<MigreringSimuleringKontrollResultatMeldingV1>,
        context: MessageContext,
    ) {
        medling.lagre(
            opprinnelse = KafkaMeldingV1.KafkaMeldingOpprinnelse.Intern,
            migreringRepository = migreringRepository,
        )

        if (medling.hendelse == null) {
            logger.warn { "Mottatt melding med null hendelse" }
            return
        }

        if (medling.hendelse.feilet.isNotEmpty()) {
            MigreringAvbruttMeldingV1
                .fra(
                    medling.hendelse,
                    mapOf(
                        "kode" to "SIMULERING_KONTROLL_FEILET",
                        "beskrivelse" to medling.hendelse.feilet.joinToString { "${it.navn} (${it.uuid})" },
                    ),
                ).publiser(context = context)
        } else {
            MigreringBekreftetMelding
                .fra(
                    kilde = medling.hendelse,
                ).publiser(context = context)
        }
    }

    @WithSpan("migrering.hent_opplysninger")
    private suspend fun hentOpplysningerForSak(
        sakId: Int,
        initiertAv: String,
        migreringTidspunkt: LocalDateTime,
    ): List<Opplysning<*>> =
        coroutineScope {
            val sakTilMigrering = arenaMigreringRepository.hentSakTilMigrering(sakId, migreringTidspunkt)

            val parentContext = Context.current()
            val deferredOpplysninger =
                aktiveProdusenter.map { produsent ->
                    async {
                        val span =
                            tracer
                                .spanBuilder("migrering.produser_opplysning")
                                .setParent(parentContext)
                                .setAttribute(
                                    "migrering.opplysning_id",
                                    produsent.opplysningsId.toString(),
                                ).setAttribute(
                                    "migrering.opplysning_navn",
                                    produsent.opplysningsNavn,
                                ).startSpan()
                        try {
                            withContext(parentContext.with(span).asContextElement()) {
                                produsent.produser(
                                    MigreringsKontekst(
                                        sakTilMigrering = sakTilMigrering,
                                        migreringsId = UUID.randomUUID(),
                                        initiertAv = initiertAv,
                                        opprettetTidspunkt = migreringTidspunkt,
                                    ),
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            span.setStatus(StatusCode.ERROR, "Opplysningsprodusenten feilet")
                            throw MigreringsException("Feilet i ${produsent.opplysningsId}", e)
                        } finally {
                            span.end()
                        }
                    }
                }

            deferredOpplysninger.awaitAll()
        }

    fun hentMigrering(migreringId: UUID): Migrering? = migreringRepository.hentMigrering(migreringId)

    fun hentOppdateringer(
        migreringId: UUID,
        lastEventId: Long,
        limit: Int,
    ): List<MigreringHendelse> {
        require(lastEventId >= 0) { "Cursor må være 0 eller større" }
        require(limit in 1..100) { "Limit må være mellom 1 og 100" }
        return migreringRepository.migreringHendelser(migreringId, lastEventId, limit)
    }

    fun hentMigreringHendelse(hendelseId: Long): Pair<String, MigreringHendelseResponse>? {
        val hendelse = migreringRepository.hentMigreringHendels(hendelseId) ?: return null

        return when (hendelse.hendelse.lowercase()) {
            "migrering_startet" -> {
                hendelse.ident to
                    MigreringStartetHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                    )
            }

            "migrering_avbrutt" -> {
                val melding = MigreringAvbruttMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    MigreringAvbruttHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        årsak = melding.årsak,
                    )
            }

            "migrering_manglende_opplysninger" -> {
                val melding = MigreringManglendeOpplysningerMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    MigreringManglendeOpplysningerHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        manglendeOpplysninger =
                            melding.manglendeOpplysninger.map {
                                ManglendeOpplysningResponse(
                                    uuid = it.uuid,
                                    navn = it.navn,
                                    datatype = it.datatype.tilRespons(),
                                )
                            },
                        opplysninger =
                            melding.opplysninger.map {
                                it.tilRespons()
                            },
                    )
            }

            "migrering_opplysninger" -> {
                val melding = MigreringOpplysningerMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    MigreringOpplysningerHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        opplysninger =
                            melding.opplysninger.map {
                                it.tilRespons()
                            },
                    )
            }

            "migrering_simulering_resultat" -> {
                val melding = MigreringSimuleringResultatMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    MigreringSimuleringResultatHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        simulerteOpplysninger =
                            melding.simulerteOpplysninger.map {
                                val opplysning = it.perioder.first()
                                TypetOpplysningResponse(
                                    navn = it.navn,
                                    verdi = opplysning.verdi.tilRespons(),
                                    uuid = it.opplysningTypeId,
                                )
                            },
                    )
            }

            MigreringSimuleringKontrollResultatMeldingV1.EVENT_NAME -> {
                val melding = MigreringSimuleringKontrollResultatMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    MigreringSimuleringKontrollResultatHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        ok =
                            melding.ok.map {
                                it.tilRespons()
                            },
                        feilet =
                            melding.feilet.map {
                                it.tilRespons()
                            },
                    )
            }

            BehandlingOpprettetMeldingV1.EVENT_NAME -> {
                val melding = BehandlingOpprettetMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    BehandlingOpprettetHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        behandlingId = melding.behandlingId,
                    )
            }

            ForslagTilBehandlingsresultatMeldingV1.EVENT_NAME -> {
                val melding = ForslagTilBehandlingsresultatMeldingV1.fra(hendelse.data)
                hendelse.ident to
                    ForslagTilBehandlingsresultatHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                        opplysninger =
                            melding.opplysninger.map {
                                val opplysning = it.perioder.first()
                                TypetOpplysningResponse(
                                    navn = it.navn,
                                    verdi = opplysning.verdi.tilRespons(),
                                    uuid = it.opplysningTypeId,
                                )
                            },
                    )
            }

            MigreringBekreftetMelding.EVENT_NAME -> {
                hendelse.ident to
                    MigreringBekreftetHendelseResponse(
                        id = hendelse.id,
                        meldingId = hendelse.meldingId,
                        tidspunkt = hendelse.tidspunkt,
                        opprinnelse = hendelse.opprinnelse,
                        hendelse = hendelse.hendelse,
                    )
            }

            else -> {
                null
            }
        }
    }

    fun hentMigreringMelding(meldingId: UUID): JsonMessage? = migreringRepository.hentMigreringMelding(meldingId)

    fun hentMigreringerForSak(sakId: Int): List<Migrering> = migreringRepository.hentMigreringerForSak(sakId)

    fun hentBulkMigreringer(limit: Int): List<BulkMigrering> = migreringRepository.hentBulkMigreringer(limit)

    fun hentMigreringerForBulk(bulkMigreringId: UUID): List<Migrering> = migreringRepository.hentMigreringerForBulk(bulkMigreringId)

    fun hentMigreringsutvalg(antall: Int): List<ArenaMigreringsutvalg> =
        arenaMigreringRepository.hentMigreringsutvalg(antall = antall, dev = isDev)

    fun hentMigreringsutvalgForSak(sakId: Int): ArenaMigreringsutvalg? =
        arenaMigreringRepository.hentMigreringsutvalg(sakId = sakId, dev = isDev).firstOrNull()
}

internal fun OpplysningsverdiDTO.tilRespons(): TypetOpplysningVerdi = objectMapper.convertValue(this, TypetOpplysningVerdi::class.java)

internal fun Datatype.tilRespons(): OpplysningDatatype = OpplysningDatatype.valueOf(name.uppercase())

internal fun Opplysning<*>.tilRespons(): OpplysningResponse =
    OpplysningResponse(
        navn = navn,
        uuid = uuid,
        datatype = datatype.tilRespons(),
        verdi = verdi?.let { tilTypetVerdi(datatype, it) },
    )

internal fun OpplysningKontrollResultat.tilRespons(): OpplysningKontrollResultatResponse =
    OpplysningKontrollResultatResponse(
        uuid = uuid,
        navn = navn,
        ok = ok,
        datatype = datatype.tilRespons(),
        dpSakVerdi = dpSakVerdi?.let { tilKontrollVerdi(datatype, it) },
        arenaVerdi = arenaVerdi?.let { tilKontrollVerdi(datatype, it) },
    )

// Inntekt sammenlignes på inntektsId, og er en tekst i TypetOpplysningVerdi, som i dp-behandling.
private fun tilKontrollVerdi(
    datatype: Datatype,
    verdi: Any,
): TypetOpplysningVerdi =
    if (datatype == Datatype.Inntekt) {
        val inntektsId = verdi as? String ?: verdi.tilInntekt()?.inntektsId.orEmpty()
        TekstOpplysningVerdi(inntektsId, TekstOpplysningVerdiDatatype.INNTEKT)
    } else {
        objectMapper.convertValue(typetJson(datatype, verdi), TypetOpplysningVerdi::class.java)
    }

private fun tilTypetVerdi(
    datatype: Datatype,
    verdi: Any,
): ArenaOpplysningVerdi = objectMapper.convertValue(typetJson(datatype, verdi), ArenaOpplysningVerdi::class.java)

private fun typetJson(
    datatype: Datatype,
    verdi: Any,
): Map<String, Any?> =
    if (datatype == Datatype.Barn) {
        val barneliste = objectMapper.convertValue(verdi, BarnListe::class.java)
        mapOf("datatype" to datatype.navn, "verdi" to barneliste.barn, "søknadBarnId" to barneliste.søknadbarnId)
    } else {
        mapOf("datatype" to datatype.navn, "verdi" to verdi)
    }
