plugins {
    id("common")
    application
    kotlin("plugin.serialization") version "2.4.21"
    alias(libs.plugins.shadow.jar)
}

repositories {
    mavenLocal()
}

dependencies {

    val dpBibliotekerVersion = "2026.10.22-06.22.e2d33d69479c"

    implementation(project(path = ":konfigurasjon"))
    implementation(project(path = ":openapi"))
    implementation(project(path = ":arena-innsyn"))
    implementation(project(path = ":arena-migrering"))
    implementation(project(path = ":arena-statisikk"))
    implementation(project(path = ":uuid-v7"))

    implementation(libs.bundles.jackson)
    implementation("no.nav.dagpenger:stpeter-plugin:2026.11.19-18.47.94546ad11953")
    implementation(libs.rapids.and.rivers)

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-slf4j:1.11.0")
    implementation("com.oracle.database.jdbc:ojdbc11:23.26.4.0.0")
    // implementation(libs.kotlinquery)
    implementation(libs.konfig)
    implementation(libs.kotlin.logging)
    implementation("io.opentelemetry.instrumentation:opentelemetry-instrumentation-annotations:2.34.0")
    implementation("io.opentelemetry:opentelemetry-api:1.68.0")
    implementation("io.prometheus:prometheus-metrics-core:1.10.0")
    implementation("io.micrometer:micrometer-registry-prometheus:1.18.0")
    implementation("org.slf4j:slf4j-api:2.0.20")
    implementation("ch.qos.logback:logback-classic:1.6.8")
    implementation("io.ktor:ktor-server-sse:${libs.versions.ktor.get()}")
    implementation("no.nav.dagpenger:oauth2-klient:$dpBibliotekerVersion")

    implementation(libs.bundles.postgres)

    implementation(libs.bundles.ktor.client)
    implementation(libs.bundles.ktor.server)
    implementation("no.nav.dagpenger:ktor-client-metrics:2026.11.12-12.16.6c115ef19241")

    implementation("io.ktor:ktor-server-core-jvm:${libs.versions.ktor.get()}")
    implementation("io.ktor:ktor-server-cio:${libs.versions.ktor.get()}")
    implementation("io.ktor:ktor-server-swagger:${libs.versions.ktor.get()}")
    implementation("io.ktor:ktor-server-content-negotiation:${libs.versions.ktor.get()}")
    implementation("io.ktor:ktor-server-status-pages:${libs.versions.ktor.get()}")
    implementation("io.ktor:ktor-server-metrics-micrometer:${libs.versions.ktor.get()}")
    implementation("io.ktor:ktor-serialization-jackson3:${libs.versions.ktor.get()}")

    testImplementation("io.kotest:kotest-assertions-core-jvm:${libs.versions.kotest.get()}")
    testImplementation("io.kotest:kotest-assertions-json:${libs.versions.kotest.get()}")
    testImplementation(libs.rapids.and.rivers.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mock.oauth2.server)
    testImplementation("io.ktor:ktor-server-test-host-jvm:${libs.versions.ktor.get()}")
    testImplementation("io.ktor:ktor-client-content-negotiation:${libs.versions.ktor.get()}")
    testImplementation("com.approvaltests:approvaltests:31.1.0")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
    testImplementation("io.kotest:kotest-runner-junit5:${libs.versions.kotest.get()}")
    testImplementation("org.testcontainers:testcontainers-oracle-free:2.0.5")
    testImplementation(libs.bundles.postgres.test)
    testImplementation("no.nav.dagpenger:stpeter-plugin-test:2026.11.19-18.47.94546ad11953")
    testRuntimeOnly("org.flywaydb:flyway-database-oracle:13.13.0")
}

application {
    mainClass.set("no.nav.dagpenger.migrering.AppKt")
}

tasks.shadowJar {
    filesMatching("META-INF/services/**") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    mergeServiceFiles()
}
