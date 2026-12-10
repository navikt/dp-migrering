package no.nav.dagpenger.migrering.arena.migrering.meldinger

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class MigreringManglendeOpplysningerMeldingSpec :
    StringSpec({

        "skal kunne serialisere og deserialisere MigreringManglendeOpplysningerMeldingV1" {
            val meldingFraJson =
                MigreringManglendeOpplysningerMeldingV1.fra(json)

            val meldingFraJsonMessage =
                MigreringManglendeOpplysningerMeldingV1.fra(
                    meldingFraJson.toJsonMessage(),
                )

            meldingFraJson shouldBe meldingFraJsonMessage
        }
    })

// language=json
private val json =
    """
    {
      "@id": "6b546339-8d23-45c2-8070-08ab38cde35b",
      "ident": "12345678909",
      "sakId": 1,
      "@opprettet": "2026-11-26T14:19:49.5820573",
      "initiertAv": "Z000000",
      "simulering": true,
      "@event_name": "migrering_manglende_opplysninger",
      "migreringId": "01a21803-2047-71bc-aea5-71cab5dc417d",
      "opplysninger": [],
      "migreringTidspunkt": "2026-11-26",
      "manglendeOpplysninger": [
        {
          "navn": "Fødselsdato",
          "uuid": "0194881f-940b-76ff-acf5-ba7bcb367233"
        },
        {
          "navn": "Antall dager som er forbrukt",
          "uuid": "01992934-66e4-7606-bdd3-c6c9dd420ffd"
        },
        {
          "navn": "Antall dager som gjenstår",
          "uuid": "01992956-e349-76b1-8f68-c9d481df3a32"
        },
        {
          "navn": "Gjenstående egenandel",
          "uuid": "01997b70-a12c-7622-bff8-82a20687e640"
        }
      ]
    }
    """.trimIndent()
