package no.nav.dagpenger.migrering.arena.migrering.mottak

import no.nav.dagpenger.migrering.konfigurasjon.Feature
import no.nav.dagpenger.migrering.konfigurasjon.unleash

fun vedMigreringEnabled(block: () -> Unit) {
    if (unleash.isEnabled(Feature.START_MIGRERING.navn)) {
        block()
    }
}
