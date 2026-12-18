package com.meucoach.core.domain.architecture

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.io.File

/**
 * Trava de arquitetura (T-17 fatia 1, AGENTS §3.1): `core:model`, `core:domain` e
 * `core:coach-contract` são Kotlin/JVM puro — nada de Android, Room, Compose,
 * Hilt/DI ou rede nos imports de produção. E os baselines do detekt só encolhem:
 * dívida nova se resolve no código, não virando entrada de baseline.
 */
class CoreArchitectureTest {

    @Test
    fun `core modules do not import android room compose hilt or network`() {
        val root = repoRoot()
        val scanned = PURITY_MODULES.flatMap { module ->
            val dir = File(root, "core/$module/src/main")
            assertThat(dir).describedAs("module dir for $module").isDirectory()
            dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        }
        assertThat(scanned).isNotEmpty()

        val violations = scanned.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, raw ->
                val line = raw.trim()
                if (!line.startsWith("import ")) return@mapIndexedNotNull null
                val fqcn = line.removePrefix("import ").substringBefore(" as ").trim()
                if (FORBIDDEN_PREFIXES.any { fqcn.startsWith(it) }) {
                    "${file.path}:${index + 1}: import $fqcn"
                } else {
                    null
                }
            }
        }

        assertThat(violations).describedAs("forbidden imports in pure-Kotlin core modules").isEmpty()
    }

    @Test
    fun `detekt baselines only shrink`() {
        val root = repoRoot()
        val violations = BASELINE_CEILINGS.mapNotNull { (relativePath, ceiling) ->
            val file = File(root, relativePath)
            val count = if (file.isFile) file.readText().split("<ID>").size - 1 else 0
            if (count > ceiling) {
                "$relativePath has $count baseline entries, ceiling is $ceiling (baselines only shrink — fix the code instead)"
            } else {
                null
            }
        }

        assertThat(violations).describedAs("detekt baseline growth").isEmpty()
    }

    private fun repoRoot(): File = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .firstOrNull { candidate ->
            File(candidate, "settings.gradle.kts").isFile && File(candidate, "core/domain/src/main").isDirectory
        }
        ?: error("Could not locate repo root (settings.gradle.kts + core/domain) from user.dir")

    private companion object {
        val PURITY_MODULES = listOf("model", "domain", "coach-contract")

        val FORBIDDEN_PREFIXES = listOf(
            "android.",
            "androidx.compose.",
            "androidx.room.",
            "androidx.hilt.",
            "dagger.",
            "javax.inject.",
            "io.ktor.",
            "okhttp3.",
        )

        // Contagem atual dos baselines (18/12/2026, T-17). Ao reduzir um baseline,
        // baixe o teto junto; aumentar é proibido (dívida nova vai para o código).
        val BASELINE_CEILINGS = mapOf(
            "app/config/detekt/baseline.xml" to 34,
            "core/domain/config/detekt/baseline.xml" to 43,
            "core/data/config/detekt/baseline.xml" to 13,
        )
    }
}
