plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kover)
    alias(libs.plugins.detekt)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.assertj)
    testImplementation(libs.json)
}

kover {
    reports {
        verify {
            rule {
                minBound(85)
            }
        }
    }
}

tasks.named("check") {
    dependsOn("koverVerify")
}

// Detekt (T-02): análise estática de build, sem dependência de runtime no APK.
detekt {
    source.setFrom("src/main/kotlin", "src/main/java")
    buildUponDefaultConfig = true
    parallel = true
    config.from(rootProject.files("config/detekt/detekt.yml"))
    baseline = file("config/detekt/baseline.xml")
}

tasks.named("check") {
    dependsOn(tasks.matching { it.name == "detekt" || it.name == "detektDebug" })
}
