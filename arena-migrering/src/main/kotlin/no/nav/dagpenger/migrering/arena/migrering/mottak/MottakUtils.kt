package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import no.nav.dagpenger.migrering.konfigurasjon.Feature
import no.nav.dagpenger.migrering.konfigurasjon.unleash

fun vedMigreringEnabled(block: () -> Unit) {
    if (unleash.isEnabled(Feature.START_MIGRERING.navn)) {
        block()
    }
}

fun JsonMessage.migreringId(): String =
    this["migreringId"].asString() ?: this["behandletHendelse.id"].asString() ?: error("Fant ikke migreringId")
