package com.meucoach.core.model

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class SessionDayRulesTest {
    @Test
    fun `pins the shared executable minimums`() {
        assertThat(SessionDayRules.MIN_EASY_MINUTES).isEqualTo(20)
        assertThat(SessionDayRules.MIN_QUALITY_MINUTES).isEqualTo(25)
        assertThat(SessionDayRules.MIN_LONG_MINUTES).isEqualTo(30)
        assertThat(SessionDayRules.MIN_EASY_MINUTES).isLessThan(SessionDayRules.MIN_QUALITY_MINUTES)
        assertThat(SessionDayRules.MIN_QUALITY_MINUTES).isLessThan(SessionDayRules.MIN_LONG_MINUTES)
    }
}
