package com.example.fcc.ui.components

internal enum class SourcesAnchor { Expanded, Half, Hidden }

internal fun settleSourcesAnchor(
    startedExpanded: Boolean,
    displacement: Float,
    verticalVelocity: Float,
    expandTravel: Float,
    hideTravel: Float,
    flingThreshold: Float,
    cancelled: Boolean = false,
): SourcesAnchor {
    val origin = if (startedExpanded) SourcesAnchor.Expanded else SourcesAnchor.Half
    if (cancelled) return origin
    val downTravel = if (startedExpanded) expandTravel else hideTravel
    if (displacement > 1f && downTravel > 1f &&
        (displacement >= downTravel * .28f || verticalVelocity >= flingThreshold))
        return if (startedExpanded) SourcesAnchor.Half else SourcesAnchor.Hidden
    if (!startedExpanded && displacement < -1f && expandTravel > 1f &&
        (-displacement >= expandTravel * .28f || verticalVelocity <= -flingThreshold))
        return SourcesAnchor.Expanded
    return origin
}
