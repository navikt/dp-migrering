package no.nav.dagpenger.migrering.arena.migrering

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import no.nav.dagpenger.arena.migrering.api.models.BarnOpplysningVerdi
import no.nav.dagpenger.arena.migrering.api.models.InntektOpplysningVerdi
import no.nav.dagpenger.arena.migrering.api.models.OpplysningDatatype
import no.nav.dagpenger.arena.migrering.api.models.OpplysningResponse
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Dagsats
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Datatype
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysning
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.OpplysningKontrollResultat
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.Barn
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.BarnListe
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.InntektV1
import no.nav.dagpenger.migrering.objectMapper
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

class OpplysningResponseSpec :
    StringSpec({
        val uuid = UUID.fromString("01a21803-a401-76cd-903a-64a6eb306957")
        val dato = LocalDate.of(2026, 1, 1)

        fun json(opplysning: Opplysning<*>) = objectMapper.readTree(objectMapper.writeValueAsString(opplysning.tilRespons()))

        mapOf(
            Opplysning("a", "tekst", dato, uuid) to ("tekst" to "\"tekst\""),
            Opplysning.ulid("a", "01ARZ3NDEKTSV4RRFFQ69G5FAV", dato, uuid) to ("ulid" to "\"01ARZ3NDEKTSV4RRFFQ69G5FAV\""),
            Opplysning("a", dato, dato, uuid) to ("dato" to "\"2026-01-01\""),
            Opplysning("a", 42, dato, uuid) to ("heltall" to "42"),
            Opplysning("a", 37.5, dato, uuid) to ("desimaltall" to "37.5"),
            Opplysning("a", BigDecimal("1234.56"), dato, uuid) to ("penger" to "1234.56"),
            Opplysning("a", true, dato, uuid) to ("boolsk" to "true"),
        ).forEach { (opplysning, forventet) ->
            "mapper ${forventet.first} til typet respons" {
                val respons = json(opplysning)

                respons["datatype"].asString() shouldBe forventet.first
                respons["verdi"]["datatype"].asString() shouldBe forventet.first
                respons["verdi"]["verdi"] shouldBe objectMapper.readTree(forventet.second)
            }
        }

        "mapper barn med søknadBarnId" {
            val søknadBarnId = UUID.randomUUID()
            val opplysning =
                Opplysning(
                    "a",
                    BarnListe(søknadBarnId, listOf(Barn(fødselsdato = dato, kvalifiserer = true))),
                    dato,
                    uuid,
                )

            val respons = opplysning.tilRespons()

            respons.datatype shouldBe OpplysningDatatype.BARN
            val verdi = respons.verdi.shouldBeInstanceOf<BarnOpplysningVerdi>()
            verdi.søknadBarnId shouldBe søknadBarnId
            verdi.verdi.single().fødselsdato shouldBe dato
        }

        "mapper inntekt til objekt" {
            val inntekt =
                objectMapper.readValue(
                    """
                    {
                      "inntektsId": "01M523KEMZJNQ6T9Q8AX3M6FDC",
                      "inntektsListe": [
                        {"årMåned": "2025-07", "klassifiserteInntekter": [{"beløp": 480000, "inntektKlasse": "DAGPENGER"}]}
                      ],
                      "sisteAvsluttendeKalenderMåned": "2025-07"
                    }
                    """.trimIndent(),
                    InntektV1::class.java,
                )

            val respons = Opplysning("a", inntekt, dato, uuid).tilRespons()

            respons.datatype shouldBe OpplysningDatatype.INNTEKT
            val verdi = respons.verdi.shouldBeInstanceOf<InntektOpplysningVerdi>().verdi
            verdi.inntektsId shouldBe "01M523KEMZJNQ6T9Q8AX3M6FDC"
            verdi.sisteAvsluttendeKalenderMåned shouldBe "2025-07"
            verdi.inntektsListe
                .single()
                .klassifiserteInntekter
                .single()
                .beløp shouldBe BigDecimal(480000)
        }

        "inntekt som er lest uten type (map) mappes likt" {
            val verdi = mapOf("inntektsId" to "1", "inntektsListe" to emptyList<Any>(), "sisteAvsluttendeKalenderMåned" to "2025-07")
            val json = mapOf("navn" to "a", "uuid" to uuid, "datatype" to "inntekt", "verdi" to verdi)
            val opplysning = objectMapper.readValue(objectMapper.writeValueAsString(json), Opplysning::class.java)

            opplysning.tilRespons().verdi.shouldBeInstanceOf<InntektOpplysningVerdi>()
        }

        "beholder datatype når verdien mangler" {
            val respons: OpplysningResponse = Opplysning.ulid("a", null, null, uuid).tilRespons()

            respons.datatype shouldBe OpplysningDatatype.ULID
            respons.verdi shouldBe null
        }

        "alle datatyper har en tilsvarende datatype i API-et" {
            Datatype.entries.forEach { it.tilRespons().value shouldBe it.navn }
        }

        "mapper kontrollresultat med typet verdi" {
            val resultat =
                OpplysningKontrollResultat(
                    uuid = uuid,
                    navn = "a",
                    ok = false,
                    dpSakVerdi = BigDecimal("100.5"),
                    arenaVerdi = BigDecimal("200"),
                    datatype = Datatype.Penger,
                )

            val respons = objectMapper.readTree(objectMapper.writeValueAsString(resultat.tilRespons()))

            respons["datatype"].asString() shouldBe "penger"
            respons["dpSakVerdi"]["datatype"].asString() shouldBe "penger"
            respons["dpSakVerdi"]["verdi"].decimalValue() shouldBe BigDecimal("100.5")
            respons["arenaVerdi"]["verdi"].decimalValue() shouldBe BigDecimal("200")
        }

        "mapper kontrollresultat for inntekt som referanse" {
            val resultat = OpplysningKontrollResultat(uuid, "a", true, "01M523", "01M523", Datatype.Inntekt)

            val respons = objectMapper.readTree(objectMapper.writeValueAsString(resultat.tilRespons()))

            respons["datatype"].asString() shouldBe "inntekt"
            respons["arenaVerdi"]["datatype"].asString() shouldBe "inntekt"
            respons["arenaVerdi"]["verdi"].asString() shouldBe "01M523"
        }

        "mapper kontrollresultat for inntekt lest som objekt til inntektsId" {
            val verdi = mapOf("inntektsId" to "01M523", "inntektsListe" to emptyList<Any>(), "sisteAvsluttendeKalenderMåned" to "2025-07")
            val resultat = OpplysningKontrollResultat(uuid, "a", true, verdi, verdi, Datatype.Inntekt)

            val respons = objectMapper.readTree(objectMapper.writeValueAsString(resultat.tilRespons()))

            respons["dpSakVerdi"]["verdi"].asString() shouldBe "01M523"
        }

        "mapper kontrollresultat for barn" {
            val barn = BarnListe(null, listOf(Barn(fødselsdato = dato, kvalifiserer = true)))
            val resultat = OpplysningKontrollResultat(uuid, "a", true, barn, null, Datatype.Barn)

            val respons = resultat.tilRespons()

            respons.dpSakVerdi
                .shouldBeInstanceOf<BarnOpplysningVerdi>()
                .verdi
                .single()
                .fødselsdato shouldBe dato
            respons.arenaVerdi shouldBe null
        }

        "kontrollresultat uten datatype får datatypen til produsenten" {
            val produsent = Dagsats()
            val json = """{"uuid":"${produsent.opplysningsId}","navn":"a","ok":true,"dpSakVerdi":1,"arenaVerdi":1}"""

            val resultat = objectMapper.readValue(json, OpplysningKontrollResultat::class.java)

            resultat.datatype shouldBe produsent.datatype
        }

        "kontrollresultat for ukjent opplysning uten datatype avvises" {
            val json = """{"uuid":"$uuid","navn":"a","ok":true,"dpSakVerdi":1,"arenaVerdi":1}"""

            shouldThrow<Exception> { objectMapper.readValue(json, OpplysningKontrollResultat::class.java) }
        }

        "kontrollresultat serialiseres med datatype" {
            val resultat = OpplysningKontrollResultat(uuid, "a", true, 1, 1, Datatype.Heltall)

            objectMapper.readTree(objectMapper.writeValueAsString(resultat))["datatype"].asString() shouldBe "heltall"
        }
    })
