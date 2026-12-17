plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.kover)
    alias(libs.plugins.detekt)
}

android {
    namespace = "com.meucoach.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.meucoach.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        // Proxy do Coach (F1). Valores via -PcoachProxyUrl/-PcoachProxyToken ou
        // gradle.properties; vazio = Coach desativado com fallback determinístico.
        // Nunca commitar valores reais.
        buildConfigField(
            "String",
            "COACH_PROXY_URL",
            (project.findProperty("coachProxyUrl") as String?)?.let { "\"$it\"" } ?: "\"\"",
        )
        buildConfigField(
            "String",
            "COACH_PROXY_TOKEN",
            (project.findProperty("coachProxyToken") as String?)?.let { "\"$it\"" } ?: "\"\"",
        )

        // Facebook App ID for the Instagram Stories SDK (optional). Empty keeps
        // the direct Instagram action hidden; the generic share still works.
        buildConfigField(
            "String",
            "INSTAGRAM_APP_ID",
            (project.findProperty("instagramAppId") as String?)?.let { "\"$it\"" } ?: "\"\"",
        )

        // L1/L5.1 (ADR 0084): o padrão é tentar o aparelho primeiro quando há
        // modelo instalado e o switch do usuário está ligado. O tier real é
        // decidido em runtime; `-PcoachLocalRouting=false` é o kill switch de
        // build e força o proxy direto.
        buildConfigField(
            "boolean",
            "COACH_LOCAL_ROUTING",
            ((project.findProperty("coachLocalRouting") as String?)?.toBoolean() ?: true).toString(),
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        ndk {
            // MapLibre adds ~13 MB per ABI; 32-bit phones are out of scope for the MVP.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            // RNF-02 (ADR 0084): the local runtime is arm64-only. The app keeps
            // the x86_64 ABI for the other native libs, but shipping the LiteRT
            // JNI to an emulator only bloats the universal APK.
            excludes +=
                listOf(
                    "lib/x86_64/liblitertlm_jni.so",
                    "lib/x86_64/liblitert_jni.so",
                    "lib/x86_64/libLiteRt.so",
                    "lib/x86_64/libLiteRtClGlAccelerator.so",
                )
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // T-09: one build-managed device for the instrumented smoke suite.
        // Run with `./gradlew pixel6api35DebugAndroidTest`.
        managedDevices {
            localDevices {
                create("pixel6api35") {
                    device = "Pixel 6"
                    apiLevel = 35
                    systemImageSource = "google"
                    testedAbi = "x86_64"
                }
            }
        }
    }
}

// The golden gate is explicit: `:app:verifyRoborazziDebug`. Running the logic
// suite must not depend on Robolectric rendering full screens under load; the
// visual gate stays a separate invocation. Roborazzi tasks still configure
// their own verify/record mode.
val roborazziTaskRequested =
    gradle.startParameter.taskNames.any {
        it.contains("Roborazzi", ignoreCase = true)
    }
tasks.withType<Test>().configureEach {
    if (!roborazziTaskRequested) {
        systemProperty("roborazzi.test.verify", "false")
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:coach-contract"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.work.runtime)
    implementation(libs.maplibre)
    implementation(libs.androidx.exifinterface)
    // L3 (ADR 0084): runtime local aprovado no ADR. Pesos nunca entram no APK.
    implementation(libs.litertlm.android)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.assertj)
    testImplementation(libs.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.work.testing)
    // T-09: instrumented smoke (real Android runtime, managed device above).
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // Debug-only eval harness (synthetic scenarios, never in release); the
    // same suites run on the host and on the device with the local CoachApi.
    debugImplementation(libs.assertj)
    // L0 — probe do Gemini Nano (debug only, fora do release). Schema + compiler
    // exigidos pela Structured Output API (@Generable/@Guide, KSP >= 2.3.6).
    debugImplementation("com.google.mlkit:genai-prompt:1.0.0")
    debugImplementation("com.google.mlkit:genai-schema:1.0.0")
    kspDebug("com.google.mlkit:genai-schema-compiler:1.0.0")
}

// Gate: line coverage never regresses below the value measured when the gate was
// introduced (78.44% on 13/11/2026). Raise it as coverage improves; never lower it.
kover {
    reports {
        filters {
            excludes {
                // Debug-only harnesses (on-device probes and the synthetic eval
                // suites) never ship in release and cannot run as JVM unit
                // tests; coverage of production code stays gated at 78%.
                classes(
                    "com.meucoach.app.coach.probe.*",
                    "com.meucoach.app.ui.coach.eval.*",
                )
            }
        }
        verify {
            rule {
                minBound(78)
            }
        }
    }
}

tasks.named("check") {
    dependsOn("koverVerify")
}

// Detekt (T-02): análise estática de build, sem dependência de runtime no APK.
// Dívida pré-existente vive no baseline; código novo não adiciona achados.
detekt {
    // O gate cobre só código de produção; testes seguem o processo de review usual.
    source.setFrom("src/main/kotlin", "src/main/java")
    buildUponDefaultConfig = true
    parallel = true
    config.from(rootProject.files("config/detekt/detekt.yml"))
    baseline = file("config/detekt/baseline.xml")
}

tasks.named("check") {
    dependsOn(tasks.matching { it.name == "detekt" || it.name == "detektDebug" })
}
