package com.meucoach.app.ui.coach

import com.meucoach.core.domain.coach.CoachChatBubbles

/**
 * Presentation-only splitter of validated AI copy into chat bubbles.
 *
 * The algorithm and the limits live in [CoachChatBubbles] so the domain
 * validator can reject a response the timeline would need to collapse.
 * This wrapper keeps the existing UI call sites and constants stable.
 */
internal object CoachBubbles {
    const val MAX_CHARS = CoachChatBubbles.MAX_BUBBLE_CHARS

    fun split(text: String, limit: Int = MAX_CHARS): List<String> = CoachChatBubbles.split(text, limit)
}
