package dev.alllexey.itmoapi.myitmo.sport

import dev.alllexey.itmoapi.core.MyItmoException

/**
 * What MyITMO decided about an enrollment in one lesson ([SportApi.signInLesson]).
 *
 * Only MyITMO's own refusal decides about the lesson: the error envelope with code 137 on HTTP 400, as the server
 * answers (observed 2026-12-07), or an error envelope on HTTP 2xx, as older clients expected. It is [Full] or
 * [Rejected]. Anything else is [RetryLater].
 */
public sealed interface SportSignResult {

    /**
     * Enrolled: `error_code` 0 with a non-null `result` list of enrolled lesson IDs. MyITMO answers the same for a
     * lesson ID it does not know, and for every one of several simultaneous requests for the same lesson.
     */
    public data object Booked : SportSignResult

    /**
     * The lesson has no free places: `нельзя записать студента: нет свободных мест на занятии` as the only reason,
     * with or without the student and lesson context older servers appended to it. Another attempt may succeed once
     * a place frees up.
     */
    public data object Full : SportSignResult

    /**
     * MyITMO refused by another rule. The reasons follow `нельзя записать студента: ` separated by commas, localized
     * on the wire: the lesson is in the past, one lesson is already chosen that day, two that week, an enrollment at
     * the same time, the health group, a lesson for externs; "no free places" may be one of several. A repeated
     * request for a lesson the student is already enrolled in is refused this way too (the day's lesson and the same
     * time), without a reason of its own. Another attempt will not succeed while the reason holds. [refusal] keeps the
     * code and the untrusted `serverMessage`: never log it.
     */
    public class Rejected(public val refusal: MyItmoException.Api) : SportSignResult

    /**
     * No decision about the lesson: a network failure, a status that is neither 2xx nor the refusal on HTTP 400
     * (a server error, HTTP 400 with another code), a session or access envelope code (401, 403, 404), or a success
     * without `result` ([MyItmoException.Empty]). [cause] tells which; [MyItmoException.Auth] means the user must
     * sign in again.
     */
    public class RetryLater(public val cause: MyItmoException) : SportSignResult
}

/** What every enrollment refusal starts with; the reasons follow, separated by commas. */
private const val REFUSAL_PREFIX = "нельзя записать студента: "

/** The capacity reason. */
private const val NO_PLACES = "нет свободных мест на занятии"

/** The envelope code of an enrollment refusal. */
private const val REFUSAL_CODE = 137

/** Envelope codes that are about the session or access, not the lesson. */
private val NOT_A_REFUSAL = setOf(401, 403, 404)

internal fun sportSignResultOf(failure: MyItmoException): SportSignResult {
    if (failure !is MyItmoException.Api || !failure.refusesTheLesson()) return SportSignResult.RetryLater(failure)
    val reasons = failure.serverMessage.orEmpty().substringAfter(REFUSAL_PREFIX, "").trim()
    // Full only when nothing else stands in the way: a comma after the capacity reason starts another reason, any
    // other tail is the context older servers appended.
    val full = reasons.startsWith(NO_PLACES) && !reasons.removePrefix(NO_PLACES).trimStart().startsWith(",")
    return if (full) SportSignResult.Full else SportSignResult.Rejected(failure)
}

/** The server refuses with code 137 on HTTP 400; on HTTP 2xx any code that is not about the session is a refusal. */
private fun MyItmoException.Api.refusesTheLesson(): Boolean = when (status) {
    in 200..299 -> errorCode !in NOT_A_REFUSAL
    400 -> errorCode == REFUSAL_CODE
    else -> false
}
