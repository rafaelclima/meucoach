package com.meucoach.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Phone-shaped frame that hosts real tour content (stored plan, day decision)
 * so the first-run scenes teach where things live without inventing data.
 */
@Composable
fun TourPhoneFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = McTheme.colors
    val shape = RoundedCornerShape(36.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceElevated)
            .border(1.dp, colors.borderSubtle, shape)
            .padding(20.dp),
    ) {
        content()
    }
}

@Preview(showBackground = true)
@Composable
private fun TourPhoneFrameDarkPreview() {
    McTheme(darkTheme = true) {
        TourPhoneFrame {
            Text(text = "Conteúdo real do plano aparece aqui.")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TourPhoneFrameLightPreview() {
    McTheme(darkTheme = false) {
        TourPhoneFrame {
            Text(text = "Conteúdo real do plano aparece aqui.")
        }
    }
}
