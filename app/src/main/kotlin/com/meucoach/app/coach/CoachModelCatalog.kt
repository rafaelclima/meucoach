package com.meucoach.app.coach

/**
 * Licenses a downloadable coach model can carry. The text is shown before the
 * download and stays reachable afterwards; weights are never bundled in the
 * APK (ADR 0084 D7/D8).
 */
enum class CoachModelLicense(val id: String, val title: String, val url: String) {
    GEMMA_TERMS(
        id = "gemma",
        title = "Termos de Uso do Gemma",
        url = "https://ai.google.dev/gemma/terms",
    ),
    APACHE_2_0(
        id = "apache-2.0",
        title = "Licença Apache 2.0",
        url = "https://www.apache.org/licenses/LICENSE-2.0",
    ),
}

/**
 * One downloadable `.litertlm` model. The bytes and SHA-256 are pinned so a
 * mirror or a corrupted transfer can never install an unverified weight file.
 *
 * The official LiteRT Community repository is license-gated (Gemma Terms), so
 * the catalog lists it first and falls back to a byte-identical mirror. Both
 * URLs are public; neither carries a token.
 */
data class CoachModel(
    val id: String,
    val displayName: String,
    val version: String,
    val fileName: String,
    val bytes: Long,
    val sha256: String,
    val urls: List<String>,
    val license: CoachModelLicense,
    val minRamBytes: Long,
    /** Model passed the L4 structured-analysis eval (ANALYSIS/APPLY local). */
    val structuredAnalysis: Boolean = false,
) {
    /** Free space the app requires before starting a download (bytes × 1.5). */
    val requiredFreeBytes: Long get() = bytes + bytes / 2

    init {
        require(id.isNotBlank()) { "model id must not be blank" }
        require(fileName.endsWith(".litertlm")) { "model file must be a .litertlm file" }
        require(bytes > 0) { "model bytes must be positive" }
        require(sha256.length == 64) { "model SHA-256 must be a hex digest" }
        require(urls.isNotEmpty()) { "model needs at least one download URL" }
    }
}

/**
 * Shortlist of `docs/PRD_IA_LOCAL.md` §3.2 / ADR 0084. Since CL-08 the
 * default is the capable Gemma 4 E2B (ADR 0097 D-07, gated by the CL-01
 * two-pass spike); the 1B stays as an explicit lightweight choice.
 * The pinned file is the official int4 `.litertlm` (584,417,280 bytes,
 * SHA-256 `1325ae…98be`), not the `.task` MediaPipe format.
 */
object CoachModelCatalog {
    val Gemma3_1B = CoachModel(
        id = "gemma3-1b-it-int4",
        displayName = "Gemma 3 1B",
        version = "42d538a932e8d5b12e6b3b455f5572560bd60b2c",
        fileName = "gemma3-1b-it-int4.litertlm",
        bytes = 584_417_280L,
        sha256 = "1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be",
        urls = listOf(
            "https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/" +
                "42d538a932e8d5b12e6b3b455f5572560bd60b2c/gemma3-1b-it-int4.litertlm?download=true",
            // Byte-identical public mirror of the official gated repository.
            "https://huggingface.co/aoiandroid/Gemma3-1B-IT-litert-lm/resolve/main/" +
                "gemma3-1b-it-int4.litertlm?download=true",
        ),
        license = CoachModelLicense.GEMMA_TERMS,
        minRamBytes = 6_000_000_000L,
    )

    /**
     * LARGE-tier candidate measured in L4/L5 (ADR 0084). Apache-2.0, 4k
     * context on the device, generic build, 2.59 GB. The `-gpu` build of the
     * same repo fails constrained decoding on the S24U Adreno. The L5
     * measurement kept the 1B as the default download; CL-01 (two-pass JSON
     * planner) measured this model as the capable default, so CL-08 makes it
     * `default` and demotes the 1B to an explicit lightweight choice.
     */
    val Gemma4_E2B = CoachModel(
        id = "gemma4-e2b-it",
        displayName = "Gemma 4 E2B",
        version = "2e12bfd869b2962984f97a1f2a26807316d534cc",
        fileName = "gemma-4-E2B-it.litertlm",
        bytes = 2_588_147_712L,
        sha256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c",
        urls = listOf(
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/" +
                "2e12bfd869b2962984f97a1f2a26807316d534cc/gemma-4-E2B-it.litertlm?download=true",
        ),
        license = CoachModelLicense.APACHE_2_0,
        minRamBytes = 6_000_000_000L,
        structuredAnalysis = true,
    )

    val default: CoachModel = Gemma4_E2B

    /** Both choices shown in the offline settings screen. */
    val all: List<CoachModel> = listOf(Gemma3_1B, Gemma4_E2B)

    fun byId(id: String): CoachModel? = all.firstOrNull { it.id == id }
}
