package dev.alllexey.itmoapi.myitmo.election

import dev.alllexey.itmoapi.core.WireInstantSerializer
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** One timetable clash between two lessons of the requested flows, from [ElectionApi.getFlowIntersections].
 * Wire shape `{intersectionType, intersectionName, flow1: {id, dateStart, dateEnd}, flow2: {...}}`. The server
 * reports one entry per clashing pair of lesson occurrences over the whole semester, not one per pair of flows:
 * two flows that clash every other week give one entry per such week.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class FlowIntersection(
    /** Kind of clash. Observed only 3, with the name "Занятия проводятся в одно время" (lessons at the same time);
     * other values are undocumented.
     */
    public val intersectionType: Int = 0,
    /** Localized description of [intersectionType], shown by the web client as is. */
    public val intersectionName: String = "",
    /** The lesson of the first flow. Which flow of the pair comes first is server order. */
    public val flow1: FlowIntersectionLesson = FlowIntersectionLesson(),
    /** The lesson of the second flow. */
    public val flow2: FlowIntersectionLesson = FlowIntersectionLesson(),
)

/** One lesson occurrence on either side of a [FlowIntersection].
 * Instants are absolute; show them in [dev.alllexey.itmoapi.core.MOSCOW], not the device time zone.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class FlowIntersectionLesson(
    /** Flow identifier, one of the requested flow ids. */
    public val id: Long = 0,
    /** Lesson start, from an offset date-time such as `2026-09-09T09:50:00+03:00`. */
    @Serializable(with = WireInstantSerializer::class)
    public val dateStart: Instant = Instant.fromEpochSeconds(0),
    /** Lesson end, from an offset date-time. */
    @Serializable(with = WireInstantSerializer::class)
    public val dateEnd: Instant = Instant.fromEpochSeconds(0),
)
