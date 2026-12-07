package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import com.github.navikt.tbd_libs.rapids_and_rivers_api.MessageProblems
import io.github.oshai.kotlinlogging.KotlinLogging
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringManglendeOpplysningerMeldingV1

class LesMeldingSpec :
    StringSpec({
        "avviser melding med ukjent datatype uten å kaste" {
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
            val packet = JsonMessage(json, MessageProblems(json))

            val resultat =
                lesMeldingEllerAvvis(packet, "migrering_manglende_opplysninger", KotlinLogging.logger {}) {
                    MigreringManglendeOpplysningerMeldingV1.fra(packet)
                }

            resultat shouldBe null
        }
    })
