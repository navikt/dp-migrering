package no.nav.dagpenger.migrering.arena.migrering

import com.github.navikt.tbd_libs.rapids_and_rivers.JsonMessage
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysning
import java.time.LocalDateTime
import java.util.UUID
import kotlin.reflect.KClass

interface MigreringRepository {
    fun lagreMigrering(message: Migrering)

    fun lagreBulkMigrering(bulkMigrering: BulkMigrering)

    fun hentMigrering(migreringId: UUID): Migrering?

    fun hentBulkMigreringer(limit: Int = 25): List<BulkMigrering>

    fun hentMigreringerForBulk(bulkMigreringId: UUID): List<Migrering>

    fun purgeSimuleringMigreringer(olderThan: LocalDateTime): Int

    fun lagreOpplysninger(
        migreringId: UUID,
        opplysninger: List<Opplysning<*>>,
    )

    fun <T : Any> hentOpplysning(
        migreringId: UUID,
        opplysningId: UUID,
        verdiType: KClass<T>,
    ): Opplysning<T>?

    fun markereOpplysningerSomMigrert(
        migreringId: UUID,
        opplysninger: List<Opplysning<*>>,
    )

    fun markereBehandlingOpprettet(
        migreringId: UUID,
        behandlingId: UUID,
    )

    fun oppdatereMigreringStatus(
        migreringId: UUID,
        status: Migrering.Status,
    )

    fun hentManglendeOpplysningerForMigrering(
        migreringId: UUID,
        opplysninger: List<UUID>,
    ): List<MigreringOpplysning>

    fun hentOpplysningerForMigrering(migreringId: UUID): List<MigreringOpplysning>

    fun lagreMigreringHendelse(
        migreringId: UUID,
        meldingId: UUID,
        hendelse: String,
        ident: String,
        jsonData: String,
        opprinnelse: String,
        tidspunkt: LocalDateTime,
    )

    fun hentMigreringHendels(id: Long): MigreringHendelse?

    fun migreringHendelser(
        migreringId: UUID,
        lastEventId: Long = 0,
        limit: Int = 10,
    ): List<MigreringHendelse>

    fun lagreMigreringMelding(melding: JsonMessage)

    fun hentMigreringMelding(meldingId: UUID): JsonMessage?

    fun hentMigreringerForSak(sakId: Int): List<Migrering>
}
