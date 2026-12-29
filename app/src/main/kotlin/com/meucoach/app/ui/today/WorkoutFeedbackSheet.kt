package com.meucoach.app.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.activitydetail.WorkoutFeedbackCard
import com.meucoach.app.ui.activitydetail.WorkoutFeedbackUi
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTheme

/**
 * One-shot celebration after a completion recorded from Hoje (ADR 0111): the
 * elevated adherence card with the animated stars, then navigation to the run
 * or a neutral close. Shown only from the completion result in
 * [TodayViewModel]; reopening the day never resurrects it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkoutFeedbackSheet(
    feedback: WorkoutFeedbackUi,
    onDismiss: () -> Unit,
    onOpenActivity: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = Modifier.testTag("workout-feedback-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            WorkoutFeedbackCard(feedback = feedback, celebrating = true)
            if (onOpenActivity != null) {
                Spacer(modifier = Modifier.height(16.dp))
                McPrimaryButton(
                    text = "Ver a corrida",
                    onClick = {
                        onOpenActivity()
                        onDismiss()
                    },
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workout-feedback-sheet-open-activity"),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            McTextButton(
                text = "Fechar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
                    .testTag("workout-feedback-sheet-close"),
            )
        }
    }
}
