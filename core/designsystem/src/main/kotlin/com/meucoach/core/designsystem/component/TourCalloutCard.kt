package com.meucoach.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Speech balloon of a guided tour stop: heading (receives TalkBack focus on
 * entry), a body of at most one short paragraph and at most one primary
 * action, plus an optional skip-all text button.
 */
@Composable
fun TourCalloutCard(
    title: String,
    body: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipAll: (() -> Unit)? = null,
    skipAllLabel: String? = null,
) {
    val colors = McTheme.colors
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(title) {
        runCatching { focusRequester.requestFocus() }
    }
    McCard(variant = McCardVariant.ELEVATED, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .focusable()
                    .semantics { heading() }
                    .testTag("tour-spotlight-title"),
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            McPrimaryButton(
                text = primaryLabel,
                onClick = onPrimaryClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("tour-spotlight-primary"),
            )
            if (onSkipAll != null && skipAllLabel != null) {
                McTextButton(
                    text = skipAllLabel,
                    onClick = onSkipAll,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                        .testTag("tour-spotlight-skip"),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TourCalloutCardDarkPreview() {
    McTheme(darkTheme = true) {
        TourCalloutCard(
            title = "Treino de hoje",
            body = "Treino de hoje, com o porquê. Toque em Por quê para auditar a decisão.",
            primaryLabel = "Entendi",
            onPrimaryClick = {},
            onSkipAll = {},
            skipAllLabel = "Pular tudo",
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TourCalloutCardLightPreview() {
    McTheme(darkTheme = false) {
        TourCalloutCard(
            title = "Treino de hoje",
            body = "Treino de hoje, com o porquê. Toque em Por quê para auditar a decisão.",
            primaryLabel = "Entendi",
            onPrimaryClick = {},
            onSkipAll = {},
            skipAllLabel = "Pular tudo",
        )
    }
}
