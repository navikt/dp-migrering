package no.nav.dagpenger.migrering.arena.migrering

import no.nav.dagpenger.inntekt.v1.Inntekt

interface InntektClientInterface {
    suspend fun hentInntekt(inntektId: String): Inntekt
}
