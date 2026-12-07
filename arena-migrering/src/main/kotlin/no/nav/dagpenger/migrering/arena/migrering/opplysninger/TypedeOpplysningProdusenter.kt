package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import no.nav.dagpenger.behandling.api.models.BarnVerdiDTO
import no.nav.dagpenger.behandling.api.models.BarnVerdiDTOKildeDTO
import no.nav.dagpenger.behandling.api.models.BarnelisteDTO
import no.nav.dagpenger.behandling.api.models.BoolskVerdiDTO
import no.nav.dagpenger.behandling.api.models.DataTypeDTO
import no.nav.dagpenger.behandling.api.models.DatoVerdiDTO
import no.nav.dagpenger.behandling.api.models.DesimaltallVerdiDTO
import no.nav.dagpenger.behandling.api.models.HeltallVerdiDTO
import no.nav.dagpenger.behandling.api.models.OpplysningsverdiDTO
import no.nav.dagpenger.behandling.api.models.PengeVerdiDTO
import no.nav.dagpenger.behandling.api.models.TekstVerdiDTO
import no.nav.dagpenger.behandling.api.models.UlidVerdiDTO
import no.nav.dagpenger.migrering.arena.migrering.MigreringRepository
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.Barn
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.BarnListe
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.Barnekilde
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.InntektV1
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.harSammeInnholdSom
import no.nav.dagpenger.migrering.arena.migrering.opplysninger.verdier.tilInntekt
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

interface HeltallsOpplysningProdusent : OpplysningProdusent<Int> {
    override val verdiType get() = Int::class
    override val datatype get() = Datatype.Heltall

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): Int {
        require(verdi is HeltallVerdiDTO && verdi.datatype == DataTypeDTO.HELTALL) {
            "Opplysning $opplysningsId forventer datatype heltall"
        }
        return verdi.verdi
    }
}

interface BoolskOpplysningProdusent : OpplysningProdusent<Boolean> {
    override val verdiType get() = Boolean::class
    override val datatype get() = Datatype.Boolsk

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): Boolean {
        require(verdi is BoolskVerdiDTO && verdi.datatype == DataTypeDTO.BOOLSK) {
            "Opplysning $opplysningsId forventer datatype boolsk"
        }
        return verdi.verdi
    }
}

interface DatoOpplysningProdusent : OpplysningProdusent<LocalDate> {
    override val verdiType get() = LocalDate::class
    override val datatype get() = Datatype.Dato

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): LocalDate {
        require(verdi is DatoVerdiDTO && verdi.datatype == DataTypeDTO.DATO) {
            "Opplysning $opplysningsId forventer datatype dato"
        }
        return verdi.verdi
    }
}

interface DesimaltallsOpplysningProdusent : OpplysningProdusent<Double> {
    override val verdiType get() = Double::class
    override val datatype get() = Datatype.Desimaltall

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): Double {
        require(verdi is DesimaltallVerdiDTO && verdi.datatype == DataTypeDTO.DESIMALTALL) {
            "Opplysning $opplysningsId forventer datatype desimaltall"
        }
        return verdi.verdi
    }
}

interface PengeOpplysningProdusent : OpplysningProdusent<BigDecimal> {
    override val verdiType get() = BigDecimal::class
    override val datatype get() = Datatype.Penger

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): BigDecimal {
        require(verdi is PengeVerdiDTO && verdi.datatype == DataTypeDTO.PENGER) {
            "Opplysning $opplysningsId forventer datatype penger"
        }
        return verdi.verdi
    }
}

interface TekstOpplysningProdusent : OpplysningProdusent<String> {
    override val verdiType get() = String::class
    override val datatype get() = Datatype.Tekst

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): String {
        require(verdi is TekstVerdiDTO && verdi.datatype == DataTypeDTO.TEKST) {
            "Opplysning $opplysningsId forventer datatype tekst"
        }
        return verdi.verdi
    }
}

interface InntektsOpplysningProdusent : OpplysningProdusent<InntektV1> {
    override val verdiType get() = InntektV1::class
    override val datatype get() = Datatype.Inntekt

    override fun sammenlignVerdier(
        arenaVerdi: Any?,
        dpSakVerdi: Any?,
    ): Boolean {
        val arenaInntekt = arenaVerdi?.tilInntekt()
        val dpSakInntekt = dpSakVerdi?.tilInntekt()
        return dpSakInntekt?.harSammeInnholdSom(arenaInntekt) ?: false
    }

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): InntektV1? = null

    override fun kontrollerResultat(
        verdi: OpplysningsverdiDTO,
        migreringId: UUID,
        repository: MigreringRepository,
    ): OpplysningKontrollResultat {
        // Behandlingsapi-et sender inntektsreferanser som tekstverdier.
        require(
            verdi is TekstVerdiDTO &&
                (verdi.datatype == DataTypeDTO.INNTEKT || verdi.datatype == DataTypeDTO.TEKST),
        ) {
            "Opplysning $opplysningsId forventer en inntektsreferanse"
        }
        val arenaOpplysning = repository.hentOpplysning(migreringId, opplysningsId, verdiType)
        val arenaInntektsId = arenaOpplysning?.verdi?.inntektsId

        return OpplysningKontrollResultat(
            uuid = opplysningsId,
            navn = opplysningsNavn,
            ok = arenaOpplysning?.uuid == opplysningsId && arenaInntektsId == verdi.verdi,
            dpSakVerdi = verdi.verdi,
            arenaVerdi = arenaInntektsId,
            datatype = Datatype.Tekst,
        )
    }
}

interface UlidOpplysningProdusent : OpplysningProdusent<String> {
    override val verdiType get() = String::class
    override val datatype get() = Datatype.Ulid

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): String {
        require(verdi is UlidVerdiDTO && verdi.datatype == DataTypeDTO.ULID) {
            "Opplysning $opplysningsId forventer datatype ulid"
        }
        return verdi.verdi
    }
}

interface BarnOpplysningProdusent : OpplysningProdusent<BarnListe> {
    override val verdiType get() = BarnListe::class
    override val datatype get() = Datatype.Barn

    override fun verdiFraResultat(verdi: OpplysningsverdiDTO): BarnListe {
        require(verdi is BarnelisteDTO && verdi.datatype == DataTypeDTO.BARN) {
            "Opplysning $opplysningsId forventer datatype barn"
        }
        return BarnListe(
            søknadbarnId = verdi.søknadBarnId,
            barn = verdi.verdi.map { it.tilBarn() },
        )
    }
}

@Suppress("DEPRECATION")
private fun BarnVerdiDTO.tilBarn(): Barn =
    Barn(
        kilde =
            when (kilde) {
                BarnVerdiDTOKildeDTO.REGISTER -> Barnekilde.Register
                BarnVerdiDTOKildeDTO.SØKNAD -> Barnekilde.Søknad
                BarnVerdiDTOKildeDTO.SAKSBEHANDLER -> Barnekilde.Saksbehandler
                null -> null
            },
        ident = ident,
        fødselsdato = fødselsdato,
        fornavnOgMellomnavn = fornavnOgMellomnavn,
        etternavn = etternavn,
        statsborgerskap = statsborgerskap,
        oppholdsland = oppholdsland,
        kvalifiserer = kvalifiserer,
        forsørgeransvar = forsørgeransvar,
        begrunnelse = begrunnelse,
    )
