package com.meucoach.app.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.StartToRunCoordinator
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.model.TriageResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StartToRunCardViewModel @Inject constructor(
    store: StartToRunStore,
    private val coordinator: StartToRunCoordinator,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    val state: StateFlow<StartToRunState> = store.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StartToRunState.STANDARD,
    )

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun graduate() {
        viewModelScope.launch {
            coordinator.graduateByContinuousRun(timeProvider.currentDate())
            _message.value = "Começo concluído. O plano de iniciante assume a partir da próxima semana."
        }
    }

    fun leave() {
        viewModelScope.launch {
            coordinator.leaveStart()
            _message.value = "Você voltou ao plano padrão. O histórico do Começo continua no aparelho."
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}

/**
 * Profile card for the Start phase (ADR 0087). It exposes early graduation
 * after 25 continuous minutes and an explicit opt-out; it never prescribes a
 * training rule.
 */
@Composable
fun StartToRunCard(modifier: Modifier = Modifier, viewModel: StartToRunCardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    if (!state.isActive) return
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = modifier
            .fillMaxWidth()
            .testTag("start-to-run-profile-card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Começo · semana ${state.week} de 12",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = "Caminhada-corrida, 3 vezes por semana, esforço conversável. " +
                    "Sem treino forte, sem longão e sem pace/FC inventados.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            if (state.triageResult == TriageResult.POSITIVE) {
                Text(
                    text = "Sua triagem pediu atenção. Procure um profissional de saúde; " +
                        "o app não faz diagnóstico e não bloqueia seu plano.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            Text(
                text = "A formatura acontece com 25 min contínuos conversáveis ou ao completar " +
                    "12 semanas. A calibração de 30 min só entra depois.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
            McPrimaryButton(
                text = "Já corri 25 min contínuos",
                onClick = viewModel::graduate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start-to-run-graduate"),
            )
            McTextButton(
                text = "Voltar ao plano padrão",
                onClick = viewModel::leave,
                trailingArrow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start-to-run-leave"),
            )
            message?.let {
                Text(text = it, style = McTextStyles.caption, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(2.dp))
                McTextButton(
                    text = "Entendi",
                    onClick = viewModel::consumeMessage,
                    trailingArrow = false,
                    modifier = Modifier.height(48.dp),
                )
            }
        }
    }
}
