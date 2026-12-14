package no.nav.dagpenger.migrering.arena.migrering.opplysninger

import io.kotest.core.spec.style.StringSpec
import org.approvaltests.Approvals
import org.approvaltests.core.Options
import org.approvaltests.namer.ApprovalNamer
import java.io.File

class OpplysningDokumentasjon : StringSpec() {
    private companion object {
        val path =
            checkNotNull(System.getProperty("docs.dir")) {
                "Kjør testen via Gradle, eller sett -Ddocs.dir til prosjektets docs-mappe."
            }
    }

    init {
        "OpplysningDokumentasjon" {
            val markdown =
                StringBuilder(
                    """
            ># Dokumentasjon av opplysningsprodusenter
            >
            >""".trimMargin(">"),
                )

            markdown.appendLine(
                """
                >#### Opplysninger
                >|UUID|Navn|Status|Rolle|Aktiv|
                >|---|---|---|---|---|
                """.trimMargin(">"),
            )

            Opplysninger.produsenter.forEach { produsent ->
                val id = produsent.opplysningsId
                val navn = produsent.opplysningsNavn
                val rolle = produsent.rolle.name
                val aktiv = produsent.aktiv
                val status = produsent.status.name

                markdown.appendLine(
                    """
                        >|$id|$navn|$status|$rolle|$aktiv|
                        """.trimMargin(">").trimIndent(),
                )
            }

            skriv(
                "Opplysninger",
                markdown.toString(),
            )
        }
    }

    fun skriv(
        filnavn: String,
        innhold: String,
    ) {
        val namer =
            object : ApprovalNamer {
                override fun getApprovedFile(extensionWithDot: String) = File(path, "$filnavn.approved$extensionWithDot")

                override fun getReceivedFile(extensionWithDot: String) = File(path, "$filnavn.received$extensionWithDot")
            }
        Approvals.verify(
            innhold,
            Options()
                .forFile()
                .withExtension(".md")
                .forFile()
                .withNamer(namer),
        )
    }
}
