package no.nav.dagpenger.migrering.arena.migrering

import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.serialization.JsonConvertException
import no.nav.dagpenger.inntekt.v1.Inntekt
import no.nav.dagpenger.migrering.konfigurasjon.Configuration

internal class InntektClient(
    private val httpKlient: HttpClient = httpClient(httpMetricsBasename = "ktor_client_inntekt_api_metrics"),
    private val tokenProvider: () -> String,
) : InntektClientInterface {
    private val sikkerlogg = KotlinLogging.logger("tjenestekall.InntektClient")

    private val baseUrl = URLBuilder(Configuration.inntektApiUrl)
    private val inntektV2 =
        URLBuilder(baseUrl).appendPathSegments("v2", "inntekt").build()

    override suspend fun hentInntekt(inntektId: String): Inntekt {
        val url = URLBuilder(inntektV2).appendPathSegments("klassifisert", inntektId).build()
        val response =
            httpKlient.get(url) {
                header(HttpHeaders.Authorization, "Bearer ${tokenProvider.invoke()}")
                accept(ContentType.Application.Json)
            }
        return hentInntekt(response)
    }

    private suspend fun hentInntekt(response: HttpResponse) =
        try {
            response.body<Inntekt>()
        } catch (e: JsonConvertException) {
            val body = response.bodyAsText()
            sikkerlogg.error { "Feil ved oppslag på inntekt. Respons: $body" }
            throw e
        }
}
