plugins {
    kotlin("jvm") version "2.4.21"
    application
}

repositories {
    mavenCentral()
}

dependencies {
    // T-10: force the latest Netty 4.1.x patch — the Netty line shipped with
    // Ktor 3.1.2 carries HIGH/CRITICAL CVEs in the image scan (T-05).
    implementation(platform("io.netty:netty-bom:4.1.142.Final"))
    implementation("io.ktor:ktor-server-core:3.1.2")
    implementation("io.ktor:ktor-server-netty:3.1.2")
    implementation("io.ktor:ktor-server-content-negotiation:3.1.2")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.1.2")
    implementation("io.ktor:ktor-client-core:3.1.2")
    implementation("io.ktor:ktor-client-cio:3.1.2")
    implementation("io.ktor:ktor-client-content-negotiation:3.1.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("ch.qos.logback:logback-classic:1.5.18")
}

sourceSets {
    main {
        // ADR 0084 D10: the proxy and the app share the canonical prompts and
        // schemas from core:coach-contract. This build is standalone (infra/),
        // so it compiles the same source directory instead of duplicating text.
        kotlin.srcDir(rootProject.file("../../core/coach-contract/src/main/kotlin"))
    }
}

application {
    mainClass.set("com.meucoach.proxy.MainKt")
}
