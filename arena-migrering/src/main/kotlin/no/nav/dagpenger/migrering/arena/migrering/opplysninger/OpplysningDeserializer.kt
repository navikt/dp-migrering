package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.BarnListe
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.InntektV1
import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.databind.BeanProperty
import tools.jackson.databind.DatabindException
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.JavaType
import tools.jackson.databind.ValueDeserializer
import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate
import java.util.UUID

/**
 * Leser en opplysning med datatype. Meldinger fra dp-behandling og rader lagret før datatype ble innført
 * mangler feltet. Da brukes datatypen til produsenten med samme uuid, og som siste utvei utledes den av verdien.
 * Verdien leses rett fra strømmen, slik at tall som BigDecimal ikke mister presisjon.
 * Feilmeldinger nevner aldri selve verdien.
 */
internal class OpplysningDeserializer(
    private val verdiType: JavaType? = null,
) : ValueDeserializer<Opplysning<*>>() {
    override fun createContextual(
        ctxt: DeserializationContext,
        property: BeanProperty?,
    ): ValueDeserializer<*> {
        val type = ctxt.contextualType ?: property?.type
        return OpplysningDeserializer(type?.containedTypeOrUnknown(0))
    }

    override fun deserialize(
        p: JsonParser,
        ctxt: DeserializationContext,
    ): Opplysning<*> {
        if (p.currentToken() == JsonToken.START_OBJECT) p.nextToken()
        if (p.currentToken() != JsonToken.PROPERTY_NAME && p.currentToken() != JsonToken.END_OBJECT) {
            return ctxt.reportInputMismatch(this, "Opplysning må være et JSON-objekt")
        }

        var navn: String? = null
        var uuid: UUID? = null
        var gyldigFraOgMed: LocalDate? = null
        var datatypeNavn: String? = null
        var verdi: Any? = null

        while (p.currentToken() == JsonToken.PROPERTY_NAME) {
            val felt = p.currentName()
            p.nextToken()
            try {
                when (felt) {
                    "navn" -> navn = les(p, ctxt, String::class.java)
                    "uuid" -> uuid = les(p, ctxt, UUID::class.java)
                    "gyldigFraOgMed" -> gyldigFraOgMed = les(p, ctxt, LocalDate::class.java)
                    "datatype" -> datatypeNavn = les(p, ctxt, String::class.java)
                    "verdi" ->
                        verdi =
                            if (p.currentToken() == JsonToken.VALUE_NULL) null else ctxt.readValue<Any>(p, verdiType ?: objektType(ctxt))
                    else -> p.skipChildren()
                }
            } catch (_: DatabindException) {
                return ctxt.reportInputMismatch(this, "Opplysning${uuid?.let { " $it" } ?: ""} har ugyldig verdi i feltet $felt")
            }
            p.nextToken()
        }

        if (uuid == null) return ctxt.reportInputMismatch(this, "Opplysning mangler uuid")
        if (navn == null) return ctxt.reportInputMismatch(this, "Opplysning $uuid mangler navn")

        return Opplysning<Any>(navn, verdi, gyldigFraOgMed, uuid, datatype(datatypeNavn, uuid, verdi, ctxt))
    }

    private fun objektType(ctxt: DeserializationContext) = ctxt.constructType(Any::class.java)

    private fun <T> les(
        p: JsonParser,
        ctxt: DeserializationContext,
        type: Class<T>,
    ): T? = if (p.currentToken() == JsonToken.VALUE_NULL) null else ctxt.readValue(p, type)

    private fun datatype(
        oppgitt: String?,
        uuid: UUID,
        verdi: Any?,
        ctxt: DeserializationContext,
    ): Datatype {
        if (oppgitt != null) {
            return Datatype.fraNavn(oppgitt) ?: ctxt.reportInputMismatch(this, "Opplysning $uuid har ukjent datatype")
        }

        Opplysninger.datatypeFor(uuid)?.let {
            Datatype.registrerFallback("produsent")
            return it
        }

        return verdi?.let(::utledDatatype)?.also { Datatype.registrerFallback("utledet") }
            ?: ctxt.reportInputMismatch(this, "Opplysning $uuid mangler datatype og den kan ikke utledes")
    }

    // Utleder bare det som er entydig. Ulid kan ikke skilles fra tekst, og penger ikke fra desimaltall.
    private fun utledDatatype(verdi: Any): Datatype? =
        when (verdi) {
            is Boolean -> Datatype.Boolsk
            is Int, is Long, is BigInteger -> Datatype.Heltall
            is BigDecimal -> Datatype.Penger
            is Double, is Float -> Datatype.Desimaltall
            is LocalDate -> Datatype.Dato
            is String -> Datatype.Tekst
            is InntektV1 -> Datatype.Inntekt
            is BarnListe -> Datatype.Barn
            is Map<*, *> ->
                when {
                    "inntektsId" in verdi -> Datatype.Inntekt
                    "barn" in verdi -> Datatype.Barn
                    else -> null
                }

            else -> null
        }
}
