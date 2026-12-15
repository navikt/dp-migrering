package no.nav.dagpenger.migrering.arena.innsyn

import io.kotest.assertions.json.shouldBeValidJson
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import no.nav.dagpenger.migrering.arena.innsyn.TestApplication.testAzureAdToken
import no.nav.dagpenger.migrering.arena.innsyn.TestApplication.whenAllowAccessToPerson
import no.nav.dagpenger.migrering.arena.innsyn.TestApplication.withMockAuthServerAndTestApplication

class ArenaInnsynApiAuthSpec :
    StringSpec({

        "kall på rot skal returnere 200 uten body" {

            withMockAuthServerAndTestApplication {
                uautentisert(endepunkt = "/arena/innsyn").apply {
                    status shouldBe HttpStatusCode.OK
                    bodyAsText().isEmpty() shouldBe true
                }
            }
        }

        "ikke autentiserte kall på sakId skal returnere 401" {

            withMockAuthServerAndTestApplication {
                uautentisert(endepunkt = "/arena/innsyn/sak/15603478/detaljert").apply {
                    status shouldBe HttpStatusCode.Unauthorized
                }
            }
        }

        mapOf(
            "ingen grupper" to emptyList(),
            "kun en annen gruppe" to listOf("annen-gruppe"),
        ).forEach { (medlemskap, grupper) ->
            "kall på sakId med gyldig token og $medlemskap skal returnere 401" {
                withMockAuthServerAndTestApplication {
                    autentisert(
                        endepunkt = "/arena/innsyn/sak/15603478/detaljert",
                        adgrupper = grupper,
                    ).apply {
                        status shouldBe HttpStatusCode.Unauthorized
                    }
                }
            }
        }

        listOf(TestApplication.SAKSBEHANDLER_GRUPPE, TestApplication.LES_GRUPPE).forEach { gruppe ->
            "kall på sakId med kun $gruppe skal returnere 200 når StPeter gir persontilgang" {
                withMockAuthServerAndTestApplication {
                    whenAllowAccessToPerson {
                        autentisert(
                            endepunkt = "/arena/innsyn/sak/15603478/detaljert",
                            adgrupper = listOf(gruppe),
                        ).apply {
                            status shouldBe HttpStatusCode.OK
                        }
                    }
                }
            }
        }

        "hente saker for person uten saksbehandlergruppe i claim skal returnere 401" {

            withMockAuthServerAndTestApplication {
                autentisert(
                    httpMethod = HttpMethod.Get,
                    endepunkt = "/arena/innsyn/sak/person/2321609",
                    token =
                        testAzureAdToken(
                            ADGrupper = emptyList(),
                            navIdent = "Z999999",
                        ),
                ).apply {
                    status shouldBe HttpStatusCode.Unauthorized
                    bodyAsText().shouldBeValidJson()
                }
            }
        }

        "uautorisert hente saker for person kall skal returnere 401" {

            withMockAuthServerAndTestApplication {
                uautentisert(
                    httpMethod = HttpMethod.Get,
                    endepunkt = "/arena/innsyn/sak/person/2321609",
                ).apply {
                    status shouldBe HttpStatusCode.Unauthorized
                    bodyAsText().shouldBeValidJson()
                }
            }
        }

        "hente person id for person uten saksbehandlergruppe i claim skal returnere 401" {

            withMockAuthServerAndTestApplication {
                autentisert(
                    httpMethod = HttpMethod.Post,
                    endepunkt = "/arena/innsyn/person",
                    body = """{"ident":"09208333333"}""",
                    token =
                        testAzureAdToken(
                            ADGrupper = emptyList(),
                            navIdent = "Z999999",
                        ),
                ).apply {
                    status shouldBe HttpStatusCode.Unauthorized
                    bodyAsText().shouldBeValidJson()
                }
            }
        }

        "uautorisert hent person id for person kall skal returnere 401" {

            withMockAuthServerAndTestApplication {
                uautentisert(
                    httpMethod = HttpMethod.Post,
                    endepunkt = "/arena/innsyn/person",
                ).apply {
                    status shouldBe HttpStatusCode.Unauthorized
                    bodyAsText().shouldBeValidJson()
                }
            }
        }

        "hente person for person uten saksbehandlergruppe i claim skal returnere 401" {

            withMockAuthServerAndTestApplication {
                autentisert(
                    httpMethod = HttpMethod.Get,
                    endepunkt = "/arena/innsyn/person/2321609",
                    token =
                        testAzureAdToken(
                            ADGrupper = emptyList(),
                            navIdent = "Z999999",
                        ),
                ).apply {
                    status shouldBe HttpStatusCode.Unauthorized
                    bodyAsText().shouldBeValidJson()
                }
            }
        }

        "uautorisert hent person for person kall skal returnere 401" {

            withMockAuthServerAndTestApplication {
                uautentisert(
                    httpMethod = HttpMethod.Get,
                    endepunkt = "/arena/innsyn/person/2321609",
                ).apply {
                    status shouldBe HttpStatusCode.Unauthorized
                    bodyAsText().shouldBeValidJson()
                }
            }
        }
    })
