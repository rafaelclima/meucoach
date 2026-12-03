package com.meucoach.app.ui.common

import androidx.compose.ui.text.AnnotatedString
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class TimeMaskTest {
    @Test
    fun `formats four digits as HH mm only for display`() {
        assertThat(TimeMask.format("")).isEmpty()
        assertThat(TimeMask.format("0")).isEqualTo("0")
        assertThat(TimeMask.format("04")).isEqualTo("04")
        assertThat(TimeMask.format("040")).isEqualTo("04:0")
        assertThat(TimeMask.format("0400")).isEqualTo("04:00")
    }

    @Test
    fun `keeps only four digits and drops separators and letters`() {
        assertThat(TimeMask.digits("04:00")).isEqualTo("0400")
        assertThat(TimeMask.digits("4h")).isEqualTo("4")
        assertThat(TimeMask.digits("040012")).isEqualTo("0400")
    }

    @Test
    fun `maps the caret between raw digits and the masked time`() {
        assertThat(TimeMask.originalToTransformed(0)).isEqualTo(0)
        assertThat(TimeMask.originalToTransformed(2)).isEqualTo(2)
        assertThat(TimeMask.originalToTransformed(3)).isEqualTo(4)
        assertThat(TimeMask.originalToTransformed(4)).isEqualTo(5)

        assertThat(TimeMask.transformedToOriginal(0)).isEqualTo(0)
        assertThat(TimeMask.transformedToOriginal(2)).isEqualTo(2)
        assertThat(TimeMask.transformedToOriginal(3)).isEqualTo(2)
        assertThat(TimeMask.transformedToOriginal(5)).isEqualTo(4)
    }

    @Test
    fun `visual transformation keeps raw digits and inserts the colon`() {
        val result = TimeVisualTransformation.filter(AnnotatedString("0400"))

        assertThat(result.text.text).isEqualTo("04:00")
        assertThat(result.offsetMapping.originalToTransformed(0)).isEqualTo(0)
        assertThat(result.offsetMapping.originalToTransformed(2)).isEqualTo(2)
        assertThat(result.offsetMapping.originalToTransformed(3)).isEqualTo(4)
        assertThat(result.offsetMapping.transformedToOriginal(3)).isEqualTo(2)
        assertThat(result.offsetMapping.transformedToOriginal(5)).isEqualTo(4)
    }

    @Test
    fun `visual transformation also accepts a pasted value with colon`() {
        val result = TimeVisualTransformation.filter(AnnotatedString("04:00"))

        assertThat(result.text.text).isEqualTo("04:00")
        assertThat(result.offsetMapping.originalToTransformed(5)).isEqualTo(5)
        assertThat(result.offsetMapping.transformedToOriginal(5)).isEqualTo(5)
    }
}
