package com.meucoach.app.story

import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.StoryPlan
import java.util.Locale

/**
 * Display names shared by the video, the 9:16 cover and the 4:5 poster.
 *
 * The date and the distance make the files findable in the gallery without
 * opening them; the timestamp keeps two exports of the same run apart. The
 * prefix stays `meucoach-story-` so old and new files sort together.
 */
internal object StoryFileNames {
    fun video(plan: StoryPlan, stamp: Long): String = "${base(plan, stamp)}.mp4"

    fun cover(plan: StoryPlan, stamp: Long): String = "${base(plan, stamp)}-capa-9x16.png"

    fun poster(plan: StoryPlan, stamp: Long): String = "${base(plan, stamp)}-poster-4x5.png"

    /** The transparent art card; `-arte-` keeps it apart from `-poster-`. */
    fun art(plan: StoryPlan, format: ArtFormat, stamp: Long): String = "${base(plan, stamp)}-arte-${format.fileTag}.png"

    /** The photo art JPEG (ADR 0061 §2.6); `-arte-foto-` keeps both modes apart. */
    fun artPhoto(plan: StoryPlan, format: ArtFormat, stamp: Long): String =
        "${base(plan, stamp)}-arte-foto-${format.fileTag}.jpg"

    /** The foto viva MP4 (ADR 0062 §7): photo background, animated route. */
    fun photoFilm(plan: StoryPlan, stamp: Long): String = "${base(plan, stamp)}-foto-viva.mp4"

    /** Still of the finished foto viva frame, kept as the video cover. */
    fun photoFilmCover(plan: StoryPlan, stamp: Long): String = "${base(plan, stamp)}-foto-viva-capa-9x16.png"

    private fun base(plan: StoryPlan, stamp: Long): String {
        val date = plan.localDate?.toString() ?: "sem-data"
        val distance = String.format(Locale.US, "%.2f", plan.distanceKm)
        return "meucoach-story-$date-${distance}km-$stamp"
    }
}
