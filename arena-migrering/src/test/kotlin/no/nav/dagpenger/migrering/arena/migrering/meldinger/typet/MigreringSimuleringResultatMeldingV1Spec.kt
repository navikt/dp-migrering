package no.nav.dagpenger.migrering.arena.migrering.meldinger.typet

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import no.nav.dagpenger.arena.migrering.api.models.TypetOpplysningVerdi
import no.nav.dagpenger.behandling.api.models.OpplysningsverdiDTO
import no.nav.dagpenger.migrering.arena.migrering.jsonMessageFromResource
import no.nav.dagpenger.migrering.arena.migrering.meldinger.MigreringSimuleringResultatMeldingV1
import no.nav.dagpenger.migrering.arena.migrering.tilRespons
import no.nav.dagpenger.migrering.objectMapper

class MigreringSimuleringResultatMeldingV1Spec :
    StringSpec({

        "skal deserialisere migrering simulering resultat melding" {

            val melding =
                jsonMessageFromResource("/fixture/migrering_simulering_resultat.json").let {
                    MigreringSimuleringResultatMeldingV1.fra(it)
                }

            melding.ident shouldBe "12345678909"
            melding.sakId shouldBe 1
            melding.initiertAv shouldBe "Z000000"
            melding.simulering shouldBe true
        }

        listOf(
            """{"datatype":"tekst","verdi":"test"}""",
            """{"datatype":"inntekt","verdi":"test"}""",
            """{"datatype":"dato","verdi":"2026-01-01"}""",
            """{"datatype":"heltall","verdi":42}""",
            """{"datatype":"desimaltall","verdi":37.5,"enhet":"timer"}""",
            """{"datatype":"penger","verdi":1234.56}""",
            """{"datatype":"boolsk","verdi":true}""",
            """{"datatype":"barn","verdi":[]}""",
            """
            {
              "datatype":"barn",
              "søknadBarnId":"00000000-0000-0000-0000-000000000001",
              "verdi":[{
                "kilde":"Register",
                "fødselsdato":"2020-01-01",
                "forsørgeransvar":true,
                "kvalifiserer":true
              }]
            }
            """.trimIndent(),
            """{"datatype":"ulid","verdi":"01ARZ3NDEKTSV4RRFFQ69G5FAV"}""",
            """{"datatype":"periode","fom":"2026-01-01","tom":"2026-01-31"}""",
        ).forEachIndexed { index, json ->
            "bevarer JSON-formatet for typet opplysningsverdi $index" {
                val verdi = objectMapper.readValue(json, OpplysningsverdiDTO::class.java)

                val respons = verdi.tilRespons()
                val serialisert = objectMapper.writeValueAsString(respons)

                objectMapper.readTree(serialisert) shouldBe objectMapper.readTree(json)
                objectMapper.readValue(serialisert, TypetOpplysningVerdi::class.java) shouldBe respons
            }
        }
    })
