package no.nav.dagpenger.migrering.arena.migrering

import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.mockk
import no.nav.dagpenger.inntekt.v1.Inntekt
import no.nav.dagpenger.migrering.db.OracleDataSource.oracleDataSource
import java.time.LocalDateTime
import java.time.YearMonth

class ArenaMigreringOracleRepositorySpec :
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

        "skal hente migreringsdata for sakId" {

            shouldNotThrowAny {

                val migreringsdata =
                    repository.hentSakTilMigrering(sakId = 15603478, migreringTidspunkt = LocalDateTime.now())

                migreringsdata.inntekt shouldNotBe null
                migreringsdata.vilkaarsVurderinger.isNotEmpty() shouldBe true
                migreringsdata.vedtakfakta.isNotEmpty() shouldBe true
                migreringsdata.personopplysninger.isNotEmpty() shouldBe true
                migreringsdata.personFodselsdatoMigrering.isNotEmpty() shouldBe true
                migreringsdata.rettighetstype.isNotEmpty() shouldBe true
                migreringsdata.tidsbegrensetVedtak.isNotEmpty() shouldBe false
            }
        }
    })
