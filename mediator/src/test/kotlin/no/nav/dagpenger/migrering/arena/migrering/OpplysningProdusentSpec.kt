package no.nav.dagpenger.migrering.arena.migrering

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.mockk
import no.nav.dagpenger.inntekt.v1.Inntekt
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.Opplysninger
import no.nav.dagpenger.migrering.db.OracleDataSource.oracleDataSource
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID

class OpplysningProdusentSpec :
    StringSpec({
        val inntektClient = mockk<InntektClient>()

        coEvery { inntektClient.hentInntekt(any()) } returns
            Inntekt(
                inntektsId = "01KA8KQ3KTDHDH7W88MG0ACS54,",
                inntektsListe = emptyList(),
                manueltRedigert = false,
                begrunnelseManueltRedigert = null,
                sisteAvsluttendeKalenderMåned = YearMonth.now(),
                hentetTidspunkt = null,
            )
        val repository = ArenaMigreringOracleRepository(oracleDataSource(), inntektClient)

        "Skal ...." {
            val migreringsdata = repository.hentSakTilMigrering(sakId = 15603478, migreringTidspunkt = LocalDateTime.now())
            val kontekst =
                MigreringsKontekst(
                    sakTilMigrering = migreringsdata,
                    initiertAv = "EnEllerAnnenStreng",
                    migreringsId = UUID.randomUUID(),
                    opprettetTidspunkt = LocalDateTime.now(),
                )
            val opplysninger = Opplysninger.aktiveProdusenter.map { it.produser(kontekst) }
            opplysninger.isEmpty() shouldNotBe true
        }
    })
