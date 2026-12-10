package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.Barn
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.BarnListe
import no.nav.dagpenger.migrering.objectMapper
import tools.jackson.databind.DatabindException
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

class OpplysningDatatypeSpec :
    StringSpec({
        val uuid = UUID.fromString("01a21803-a401-76cd-903a-64a6eb306957")
        val dato = LocalDate.of(2026, 1, 1)

        val opplysninger: List<Opplysning<*>> =
            listOf(
                Opplysning("tekst", "tekst", dato, uuid) to Datatype.Tekst,
                Opplysning.ulid("ulid", "01ARZ3NDEKTSV4RRFFQ69G5FAV", dato, uuid) to Datatype.Ulid,
                Opplysning("dato", dato, dato, uuid) to Datatype.Dato,
                Opplysning("heltall", 42, dato, uuid) to Datatype.Heltall,
                Opplysning("desimaltall", 37.5, dato, uuid) to Datatype.Desimaltall,
                Opplysning("penger", BigDecimal("1234.56"), dato, uuid) to Datatype.Penger,
                Opplysning("boolsk", true, dato, uuid) to Datatype.Boolsk,
                Opplysning(
                    "barn",
                    BarnListe(barn = listOf(Barn(fødselsdato = dato, kvalifiserer = true))),
                    dato,
                    uuid,
                ) to Datatype.Barn,
            ).map { (opplysning, datatype) ->
                opplysning.datatype shouldBe datatype
                opplysning
            }

        opplysninger.forEach { opplysning ->
            "serialiserer og leser ${opplysning.datatype} med datatype" {
                val json = objectMapper.writeValueAsString(opplysning)

                objectMapper.readTree(json)["datatype"].asString() shouldBe opplysning.datatype.navn
                objectMapper.readValue(json, Opplysning::class.java).datatype shouldBe opplysning.datatype
            }
        }

        "ulid skilles fra tekst etter lagring" {
            val tekst = Opplysning("a", "01ARZ3NDEKTSV4RRFFQ69G5FAV", null, uuid)
            val ulid = Opplysning.ulid("a", "01ARZ3NDEKTSV4RRFFQ69G5FAV", null, uuid)

            objectMapper.readValue(objectMapper.writeValueAsString(tekst), Opplysning::class.java).datatype shouldBe Datatype.Tekst
            objectMapper.readValue(objectMapper.writeValueAsString(ulid), Opplysning::class.java).datatype shouldBe Datatype.Ulid
        }

        "beholder datatype når verdien mangler" {
            val opplysning = Opplysning.ulid("a", null, null, uuid)

            val lest = objectMapper.readValue(objectMapper.writeValueAsString(opplysning), Opplysning::class.java)

            lest.datatype shouldBe Datatype.Ulid
            lest.verdi shouldBe null
        }

        "bruker datatypen til produsenten når datatype mangler" {
            Opplysninger.produsenter.forEach { produsent ->
                val json = """{"navn":"x","uuid":"${produsent.opplysningsId}","verdi":null}"""

                objectMapper.readValue(json, Opplysning::class.java).datatype shouldBe produsent.datatype
            }
        }

        "utleder datatype fra verdien når verken datatype eller produsent finnes" {
            fun datatype(verdi: String) =
                objectMapper
                    .readValue("""{"navn":"x","uuid":"$uuid","verdi":$verdi}""", Opplysning::class.java)
                    .datatype

            datatype("true") shouldBe Datatype.Boolsk
            datatype("3") shouldBe Datatype.Heltall
            datatype("3.5") shouldBe Datatype.Desimaltall
            datatype("\"tekst\"") shouldBe Datatype.Tekst
            datatype("""{"inntektsId":"1"}""") shouldBe Datatype.Inntekt
            datatype("""{"barn":[]}""") shouldBe Datatype.Barn
        }

        "avviser opplysning som ikke har datatype og ikke lar seg utlede" {
            shouldThrow<DatabindException> {
                objectMapper.readValue("""{"navn":"x","uuid":"$uuid","verdi":null}""", Opplysning::class.java)
            }
            shouldThrow<DatabindException> {
                objectMapper.readValue("""{"navn":"x","uuid":"$uuid","verdi":{"annet":1}}""", Opplysning::class.java)
            }
        }

        "avviser ukjent datatype uten å gjengi verdien" {
            val feil =
                shouldThrow<DatabindException> {
                    objectMapper.readValue(
                        """{"navn":"x","uuid":"$uuid","datatype":"farlig","verdi":"12345678909"}""",
                        Opplysning::class.java,
                    )
                }

            feil.message shouldContain "ukjent datatype"
            feil.message shouldNotContain "12345678909"
        }

        "avviser verdi som ikke passer til typen uten å gjengi verdien" {
            val feil =
                shouldThrow<DatabindException> {
                    objectMapper.readValue(
                        """{"navn":"x","uuid":"$uuid","datatype":"heltall","verdi":"12345678909"}""",
                        objectMapper.typeFactory.constructParametricType(Opplysning::class.java, Int::class.javaObjectType),
                    )
                }

            feil.message shouldNotContain "12345678909"
        }

        "alle produsenter har en datatype som passer til verdityper" {
            val gyldige =
                mapOf(
                    String::class to listOf(Datatype.Tekst, Datatype.Ulid),
                    Int::class to listOf(Datatype.Heltall),
                    Boolean::class to listOf(Datatype.Boolsk),
                    LocalDate::class to listOf(Datatype.Dato),
                    Double::class to listOf(Datatype.Desimaltall),
                    BigDecimal::class to listOf(Datatype.Penger),
                    BarnListe::class to listOf(Datatype.Barn),
                )
            Opplysninger.produsenter.forEach { produsent ->
                gyldige[produsent.verdiType]?.shouldContain(produsent.datatype)
                    ?: (produsent.datatype shouldBe Datatype.Inntekt)
            }
        }
    })
