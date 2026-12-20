package com.meucoach.app.ui.tutorial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.R
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.component.TourHeroRoute
import com.meucoach.core.designsystem.component.TourPhoneFrame
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

/** Layer 1 of the first-run tour (PLANO_TOUR_PRIMEIRO_ACESSO §4, scene 0). */
@Composable
fun WelcomeScreen(onStart: () -> Unit, modifier: Modifier = Modifier) {
    WelcomeContent(onStart = onStart, modifier = modifier)
}

@Composable
internal fun WelcomeContent(onStart: () -> Unit, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    var showPrivacyInfo by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.tour_welcome_title)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .semantics { paneTitle = title }
                    .testTag("welcome-screen"),
                contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.Top,
            ) {
                item {
                    TourPhoneFrame {
                        TourHeroRoute(
                            contentDescription = stringResource(R.string.tour_welcome_hero_a11y),
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.app_name).uppercase(),
                            style = McTextStyles.overline,
                            color = colors.textTertiary,
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = stringResource(R.string.tour_welcome_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                        )
                        Text(
                            text = stringResource(R.string.onboarding_promise_fields),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                        )
                    }
                }
                if (showPrivacyInfo) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        McCard(variant = McCardVariant.INSET) {
                            Text(
                                text = stringResource(R.string.guide_data_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.testTag("welcome-data-info"),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                McTextButton(
                    text = stringResource(R.string.tour_welcome_data_link),
                    onClick = { showPrivacyInfo = !showPrivacyInfo },
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.testTag("welcome-data-link"),
                )
                McPrimaryButton(
                    text = stringResource(R.string.tour_welcome_cta),
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp)
                        .testTag("welcome-start"),
                )
            }
        }
    }
}
