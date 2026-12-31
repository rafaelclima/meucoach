package com.meucoach.app.coach

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Versioned DP-16 cloud consent text of the Coach Livre (ADR 0099 §2.3/§2.5):
 * independent of the legacy v4 consent and of the local model license.
 *
 * Bumping [CURRENT_VERSION] invalidates any previous acceptance: the store
 * treats a stored text version mismatch as not activated and the first new
 * cloud use asks again.
 */
object CoachLivreCloudConsent {
    const val CURRENT_VERSION = 2
    const val TITLE = "Ativar o Coach na nuvem?"

    val PARAGRAPHS: List<String> = listOf(
        "No modo Automático, quando a nuvem estiver disponível, o Coach envia sua pergunta, " +
            "a conversa (suas mensagens e as respostas do Coach), o contexto do dia sem seu " +
            "nome (data, fuso e estágio do treino) e os resultados das 15 ferramentas de " +
            "leitura (perfil, treino, plano, saúde, check-in, sono, provas e progresso) para " +
            "a DeepSeek, pelo servidor do Coach.",
        "A chave da DeepSeek fica só nesse servidor. Ele não guarda a conversa, mas a " +
            "retenção e o processamento pela DeepSeek são desconhecidos e não podem ser " +
            "verificados pelo app.",
        "No modo Preferir no aparelho, nada é enviado: o Coach lê seus dados locais somente " +
            "para leitura. A conversa fica guardada neste aparelho até você apagar; " +
            "exportar, apagar ou resetar removem só a cópia local.",
        "Se você recusar, o Coach continua no aparelho e mostra os cards determinísticos. " +
            "Você pode revogar este consentimento em Dados e serviços: ao revogar, o Coach " +
            "volta para Preferir no aparelho e novas chamadas à nuvem são bloqueadas.",
        "Este aviso é separado: não é o antigo consentimento v4 e não substitui a licença " +
            "nem a ativação do modelo local.",
    )

    const val VERSION_LINE: String = "Versão do aviso: $CURRENT_VERSION"

    val FULL_TEXT: String = (PARAGRAPHS + VERSION_LINE).joinToString("\n\n")
}

/**
 * Local named store of the DP-16 cloud consent/activation (ADR 0099
 * §2.3/§2.5). Default is **not activated**; only explicit in-app acceptance
 * activates it at the current text version; revoking clears it and blocks
 * further cloud calls. No Room, no health data and no payload are stored or
 * logged. Missing, unversioned, divergent-version, unknown or corrupt values
 * fall back to not activated (safe LOCAL).
 */
interface CoachLivreCloudConsentStore {
    val activated: StateFlow<Boolean>

    fun isActivated(): Boolean

    /** Records explicit acceptance of the current text version. */
    fun accept()

    /** Clears the acceptance; subsequent cloud calls must stay on device. */
    fun revoke()
}

/**
 * SharedPreferences implementation of [CoachLivreCloudConsentStore]. The store
 * version and accepted text version are explicit keys; any mismatch or corrupt
 * value reads as not activated instead of guessing.
 */
@Singleton
class SharedPreferencesCoachLivreCloudConsentStore @Inject constructor(@ApplicationContext context: Context) :
    CoachLivreCloudConsentStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(readActivated())
    override val activated: StateFlow<Boolean> = mutable.asStateFlow()

    override fun isActivated(): Boolean = readActivated()

    override fun accept() {
        prefs.edit()
            .putInt(KEY_STORE_VERSION, CURRENT_STORE_VERSION)
            .putInt(KEY_ACCEPTED_TEXT_VERSION, CoachLivreCloudConsent.CURRENT_VERSION)
            .putBoolean(KEY_ACTIVATED, true)
            .apply()
        mutable.value = true
    }

    override fun revoke() {
        prefs.edit().clear().apply()
        mutable.value = false
    }

    private fun readActivated(): Boolean = runCatching {
        if (prefs.getInt(KEY_STORE_VERSION, 0) != CURRENT_STORE_VERSION) return@runCatching false
        if (prefs.getInt(KEY_ACCEPTED_TEXT_VERSION, 0) != CoachLivreCloudConsent.CURRENT_VERSION) {
            return@runCatching false
        }
        prefs.getBoolean(KEY_ACTIVATED, false)
    }.getOrElse { false }

    override fun toString(): String = "SharedPreferencesCoachLivreCloudConsentStore"

    companion object {
        const val PREFS_NAME = "meucoach_coach_livre_cloud_consent"
        const val CURRENT_STORE_VERSION = 1
        const val KEY_STORE_VERSION = "consentVersion"
        const val KEY_ACCEPTED_TEXT_VERSION = "acceptedConsentVersion"
        const val KEY_ACTIVATED = "activated"
    }
}

/**
 * [CoachLivreCloudActivation] backed by the DP-16 consent store. The router
 * remains the authority: AUTO only reaches the cloud when this returns true.
 */
class CoachLivreCloudConsentActivation(private val store: CoachLivreCloudConsentStore) : CoachLivreCloudActivation {
    override fun isActivated(): Boolean = store.isActivated()
}
