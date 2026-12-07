package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import com.fasterxml.jackson.annotation.JsonValue
import io.prometheus.metrics.core.metrics.Counter

enum class Datatype(
    @get:JsonValue val navn: String,
) {
    Tekst("tekst"),
    Barn("barn"),
    Inntekt("inntekt"),
    Dato("dato"),
    Heltall("heltall"),
    Desimaltall("desimaltall"),
    Penger("penger"),
    Ulid("ulid"),
    Boolsk("boolsk"),
    ;

    companion object {
        private val fallbackTeller =
            Counter
                .builder()
                .name("arena_migrering_opplysning_datatype_fallback_total")
                .help("Antall opplysninger som kom uten datatype og fikk den utledet")
                .labelNames("kilde")
                .register()

        fun fraNavn(navn: String): Datatype? = entries.firstOrNull { it.navn.equals(navn, ignoreCase = true) }

        fun registrerFallback(kilde: String) = fallbackTeller.labelValues(kilde).inc()
    }
}
