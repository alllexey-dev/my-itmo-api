package dev.alllexey.itmoapi.myitmo.election

import dev.alllexey.itmoapi.core.WireInstantSerializer
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** One lesson occurrence of an elective flow, from [ElectionApi.getCombinedSchedule]: when and where the flow
 * meets on a given day. Every field was present and non-null in every observed item; a missing room, building
 * or teacher comes as id 0 and an empty string, not as null.
 * Instants are absolute; show them in [dev.alllexey.itmoapi.core.MOSCOW], not the device time zone.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class ElectionScheduleLesson(
    /** Flow identifier, one of the requested flow ids. */
    public val flowId: Long = 0,
    /** Discipline identifier, the same as [ElectionFlowChain.disciplineId]. */
    public val disciplineId: Long = 0,
    /** Discipline name in the language of the request (`Accept-Language`); may end with a space. */
    public val disciplineName: String = "",
    /** Lesson start, from an offset date-time such as `2026-09-02T09:50:00+03:00`. */
    @Serializable(with = WireInstantSerializer::class)
    public val timeStart: Instant = Instant.fromEpochSeconds(0),
    /** Lesson end, from an offset date-time. */
    @Serializable(with = WireInstantSerializer::class)
    public val timeEnd: Instant = Instant.fromEpochSeconds(0),
    /** Server work-type identifier. Observed 1 and 3; in the personal schedule
     * ([dev.alllexey.itmoapi.myitmo.schedule.Lesson.workTypeId]) these are lecture and practice, but this
     * endpoint sends no label to confirm that.
     */
    public val workTypeId: Int = 0,
    /** Room identifier; 0 when no room is assigned. */
    public val roomId: Long = 0,
    /** Room label, for example a room number; empty when no room is assigned. */
    public val roomName: String = "",
    /** Building identifier; 0 when no room is assigned. Observed 13 and 273, the same ids as
     * [dev.alllexey.itmoapi.myitmo.schedule.Lesson.mainBldId].
     */
    public val buildingId: Long = 0,
    /** Building address; empty when no room is assigned. */
    public val buildingName: String = "",
    /** Teacher identifier; 0 when no teacher is assigned. */
    public val teacherId: Long = 0,
    /** Teacher full name; empty when no teacher is assigned. */
    public val teacherFio: String = "",
)
