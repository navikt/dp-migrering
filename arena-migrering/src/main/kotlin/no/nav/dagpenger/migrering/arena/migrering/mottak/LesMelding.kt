package no.nav.dagpenger.migrering.arena.migrering.mottak

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import io.github.oshai.kotlinlogging.KLogger
import io.prometheus.metrics.core.metrics.Counter
import tools.jackson.core.JacksonException

private val ugyldigMeldingTeller =
    Counter
        .builder()
        .name("arena_migrering_ugyldig_melding_total")
        .help("Antall meldinger som ikke lot seg lese")
        .labelNames("event")
        .register()

/**
 * Leser meldingen, eller avviser den uten å la feilen stoppe konsumenten.
 * Loggen får bare id-er og feiltype, aldri meldingsinnholdet eller Jacksons feilmelding.
 */
internal fun <T> lesMeldingEllerAvvis(
    packet: JsonMessage,
    eventNavn: String,
    logger: KLogger,
    les: () -> T,
): T? =
    try {
        les()
    } catch (e: JacksonException) {
        ugyldigMeldingTeller.labelValues(eventNavn).inc()
        logger.error {
            "Avviste ugyldig $eventNavn: @id=${packet["@id"].asString()}, " +
                "migreringId=${packet["migreringId"].asString()}, feil=${e.javaClass.simpleName}"
        }
        null
    }
