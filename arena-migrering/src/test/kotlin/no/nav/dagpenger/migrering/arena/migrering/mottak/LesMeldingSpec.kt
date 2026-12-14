package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers.test_support.TestRapid
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.Called
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyAny
import no.nav.dagpenger.migrering.arena.migrering.MigreringMediator
import no.nav.dagpenger.migrering.arena.migrering.MigreringRepository
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringAvbruttMeldingV1
import no.nav.dagpenger.migrering.konfigurasjon.Feature
import no.nav.dagpenger.migrering.konfigurasjon.skruAvFeatures
import no.nav.dagpenger.migrering.konfigurasjon.skruPåFeature
import java.time.LocalDate
import java.util.UUID

class LesMeldingSpec :
    StringSpec({
        beforeTest {
            skruAvFeatures()
            skruPåFeature(Feature.START_MIGRERING)
        }

        afterTest {
            skruAvFeatures()
        }

        listOf<Pair<String, (TestRapid, MigreringMediator) -> MigreringMottak<*>>>(
            "migrering_startet" to ::MigreringStartetMottak,
            "migrering_avbrutt" to ::MigreringAvbruttMottak,
            "migrering_opplysninger" to ::MigreringOpplysningerMottak,
            "migrering_manglende_opplysninger" to ::MigreringManglendeOpplysningerMottak,
            "migrering_simulering_resultat" to ::MigreringSimuleringResultatMottak,
            "migrering_simulering_kontroll_resultat" to ::MigreringSimuleringKontrollResultatMottak,
            "behandling_opprettet" to ::BehandlingOpprettetMottak,
            "forslag_til_behandlingsresultat" to ::ForslagTilBehandlingsresultatMottak,
        ).forEach { (eventNavn, opprettMottak) ->
            "avviser $eventNavn med ugyldig tidspunkt uten å kalle mediatoren" {
                val testRapid = TestRapid()
                val mediator = mockk<MigreringMediator>()
                val migreringRepository = mockk<MigreringRepository>()
                opprettMottak(testRapid, mediator)

                every {
                    mediator.håndterManglendeOpplysninger(any(), any())
                    mediator.håndterOpplysninger(any())
                    mediator.håndterMigreringAvbrutt(any())
                    mediator.håndterMigreringStartet(any())
                    mediator.håndterSimuleringKontrollResultat(any(), any())
                    mediator.håndterSimuleringResultat(any(), any())
                    mediator.håndterBehandlingOpprettet(any())
                    mediator.håndterForslagTilBehandlingsresultat(any())
                } just Runs
                val melding =
                    JsonMessage.newMessage(
                        eventNavn,
                        mapOf(
                            "@opprettet" to "ugyldig-tidspunkt",
                            "migreringId" to UUID.randomUUID().toString(),
                            "ident" to "12345678909",
                            "sakId" to 1,
                            "initiertAv" to "Z000000",
                            "migreringTidspunkt" to "2026-12-08",
                            "simulering" to true,
                            "årsak" to emptyMap<String, Any>(),
                            "opplysninger" to emptyList<Any>(),
                            "manglendeOpplysninger" to emptyList<Any>(),
                            "simulerteOpplysninger" to emptyList<Any>(),
                            "behandletHendelse" to
                                mapOf(
                                    "type" to "Migrering",
                                    "id" to UUID.randomUUID().toString(),
                                ),
                            "behandlingId" to UUID.randomUUID().toString(),
                        ),
                    )

                testRapid.sendTestMessage(melding.toJson())

                testRapid.inspektør.size shouldBe 0
                verifyAny {
                    mediator.håndterManglendeOpplysninger(any(), any())
                    mediator.håndterOpplysninger(any())
                    mediator.håndterMigreringAvbrutt(any())
                    mediator.håndterMigreringStartet(any())
                    mediator.håndterSimuleringKontrollResultat(any(), any())
                    mediator.håndterSimuleringResultat(any(), any())
                    mediator.håndterBehandlingOpprettet(any())
                    mediator.håndterForslagTilBehandlingsresultat(any())
                }
                verify { migreringRepository wasNot Called }
            }
        }

        "lar Jackson-feil fra mediatoren propagere" {
            val testRapid = TestRapid()
            val mediator = mockk<MigreringMediator>()
            val migreringRepository = mockk<MigreringRepository>()
            MigreringAvbruttMottak(testRapid, mediator)
            every { mediator.håndterMigreringAvbrutt(any()) } just Runs
            val melding =
                MigreringAvbruttMeldingV1.ny(
                    ident = "12345678909",
                    migreringId = UUID.randomUUID(),
                    sakId = 1,
                    initiertAv = "Z000000",
                    migreringTidspunkt = LocalDate.of(2026, 12, 8),
                    simulering = false,
                    årsak = mapOf("kode" to "MANGELFULLE_OPPLYSNINGER"),
                )

            testRapid.sendTestMessage(melding.toJson())
            verify(exactly = 1) { mediator.håndterMigreringAvbrutt(any()) }
            verify { migreringRepository wasNot Called }
        }

        "avviser melding med ukjent datatype uten å kaste" {
            val testRapid = TestRapid()
            val mediator = mockk<MigreringMediator>()
            val migreringRepository = mockk<MigreringRepository>()
            every { mediator.håndterManglendeOpplysninger(any(), any()) } just Runs
            MigreringManglendeOpplysningerMottak(testRapid, mediator)
            val json =
                """
                {
                  "@id": "01a21803-a401-76cd-903a-64a6eb306957",
                  "@event_name": "migrering_manglende_opplysninger",
                  "@opprettet": "2026-11-26T14:19:49.5820573",
                  "ident": "12345678909",
                  "sakId": 1,
                  "initiertAv": "Z000000",
                  "simulering": true,
                  "migreringTidspunkt": "2026-11-26",
                  "migreringId": "01a21803-2047-71bc-aea5-71cab5dc417d",
                  "manglendeOpplysninger": [
                    {"navn": "x", "uuid": "01a21803-2047-71bc-aea5-71cab5dc417e", "datatype": "farlig"}
                  ],
                  "opplysninger": []
                }
                """.trimIndent()
            testRapid.sendTestMessage(json)

            testRapid.inspektør.size shouldBe 0
            verify(exactly = 1) { mediator.håndterManglendeOpplysninger(any(), any()) }
            verify { migreringRepository wasNot Called }
        }
    })
