package dev.alllexey.itmoapi.myitmo.election

import dev.alllexey.itmoapi.core.ItmoApiJson
import dev.alllexey.itmoapi.core.ItmoTransport
import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.core.toQueryValue
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** Typed MyITMO election operations. */
public interface ElectionApi {
    /** GET /api/election/students/availability; Campaign status and opening/closing instants. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getElectionAvailability(): ElectionAvailability

    /** GET /api/election/students/available_disciplines; Available elective disciplines and their semester identifiers. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getAvailableDisciplines(): List<AvailableDiscipline>

    /** POST /api/election/students/group_flow_available_disciplines; Checks completeness and compatibility using opaque groupFlow identifiers. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun validateSelectedDisciplines(groupFlowIds: List<String>): DisciplineSelectionValidation

    /** GET /api/election/students/limits/flows; Current flow capacity keyed by opaque server identifiers. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getFlowLimits(): Map<String, FlowLimit>

    /** GET /api/election/students/ordered_flow_chains; Selected disciplines and their recursive available flow trees. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getOrderedFlowChains(): List<ElectionFlowChain>

    /** GET /api/election/students/chosen_flows; Already selected flow identifiers. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getChosenFlows(): List<Long>

    /** POST /api/election/students/order/change; Replaces selected flows with the ordered identifiers.
     * Returns the server's answer, observed as `{status, name, flows}` with the resulting selected flows.
     * The shape is not guaranteed and is read field by field: a null or non-object `result`, or a `flows`
     * that is absent or not a list of integers, gives [ChangeResult.flows] null (no flow list), which differs
     * from an empty list. A nonzero error code still throws [MyItmoException.Api].
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun changeSelectedFlows(flowIds: List<Long>): ChangeResult

    /** POST /api/election/students/order/clear; Clears the current flow selection. The result (null or arbitrary JSON) is ignored. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun clearAllSelectedFlows(): Unit

    /** POST /api/election/students/order/; Replaces selected disciplines using opaque groupFlow identifiers.
     * Returns the server's answer, observed as `{flows}`: the flows the server assigned for the new set
     * of disciplines. Read like [changeSelectedFlows]: [ChangeResult.flows] is null when the answer has
     * no readable flow list, and [ChangeResult.status] and [ChangeResult.name] are usually null here.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun changeSelectedDisciplines(groupFlowIds: List<String>): ChangeResult

    /** GET /api/election/students/limits/flow_groups; Current capacity of each discipline card, keyed by the
     * opaque `groupFlow` of [AvailableDisciplineSemester.groupFlow] (the same strings the discipline writes take).
     * Same value shape as [getFlowLimits]. Observed with every available discipline listed, before any
     * discipline was selected.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getFlowGroupLimits(): Map<String, FlowLimit>

    /** GET /api/election/students/schedule/flows/{flowId}/timeline; The weeks in which the flow has lessons.
     * Each date is the Monday that starts such a week (yyyy-MM-dd), not a lesson day: a lesson on Wednesday
     * 2026-09-09 is listed as 2026-09-07. The server sends the weeks in no particular order; this method keeps
     * that order. Recurrence is expressed only by which weeks are listed (every week, every other week, a few
     * weeks); the day and time of the lessons come from [getCombinedSchedule] or [getFlowIntersections].
     * Observed only for flows of the student's selected disciplines.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getFlowTimeline(flowId: Long): List<LocalDate>

    /** POST /api/election/students/schedule/flows/intersections; Timetable clashes between the given flows over
     * the whole semester, computed by the server. The body is the JSON array of flow ids; it need not be the
     * saved selection (the web client sends its unsaved draft). An empty list means no clash; an empty body
     * answers an empty list. One [FlowIntersection] per pair of clashing lesson occurrences.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getFlowIntersections(flowIds: List<Long>): List<FlowIntersection>

    /** POST /api/election/students/schedule/combined?date_start&date_end; The lessons of the given flows in a date
     * range: one [ElectionScheduleLesson] per lesson occurrence, with time, room and teacher. The body is the
     * JSON array of flow ids. Dates go as yyyy-MM-dd. The web client asks for one week, Monday to the next
     * Monday, and lessons on the [dateEnd] day were included, so the range looks inclusive. Flows without
     * lessons in the range are simply absent. Longer ranges were not observed.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getCombinedSchedule(
        flowIds: List<Long>,
        dateStart: LocalDate,
        dateEnd: LocalDate,
    ): List<ElectionScheduleLesson>

}

internal class ElectionApiImpl(private val transport: ItmoTransport) : ElectionApi {
    override suspend fun getElectionAvailability(): ElectionAvailability = transport.result(
        ElectionAvailability.serializer(), HttpMethod.Get, "api/election/students/availability",
    )

    override suspend fun getAvailableDisciplines(): List<AvailableDiscipline> = transport.result(
        ListSerializer(AvailableDiscipline.serializer()), HttpMethod.Get, "api/election/students/available_disciplines",
    )

    override suspend fun validateSelectedDisciplines(groupFlowIds: List<String>): DisciplineSelectionValidation = transport.result(
        DisciplineSelectionValidation.serializer(), HttpMethod.Post, "api/election/students/group_flow_available_disciplines",
    ) {
        contentType(ContentType.Application.Json)
        setBody(ItmoApiJson.encodeToString(ListSerializer(String.serializer()), groupFlowIds))
    }

    override suspend fun getFlowLimits(): Map<String, FlowLimit> = transport.result(
        MapSerializer(String.serializer(), FlowLimit.serializer()), HttpMethod.Get, "api/election/students/limits/flows",
    )

    override suspend fun getOrderedFlowChains(): List<ElectionFlowChain> = transport.result(
        ListSerializer(ElectionFlowChain.serializer()), HttpMethod.Get, "api/election/students/ordered_flow_chains",
    )

    override suspend fun getChosenFlows(): List<Long> = transport.result(
        ListSerializer(Long.serializer()), HttpMethod.Get, "api/election/students/chosen_flows",
    )

    override suspend fun changeSelectedFlows(flowIds: List<Long>): ChangeResult = changeResult(
        HttpMethod.Post, "api/election/students/order/change",
    ) {
        contentType(ContentType.Application.Json)
        setBody(ItmoApiJson.encodeToString(ListSerializer(Long.serializer()), flowIds))
    }

    override suspend fun clearAllSelectedFlows(): Unit = transport.send(
        HttpMethod.Post, "api/election/students/order/clear",
    )

    override suspend fun changeSelectedDisciplines(groupFlowIds: List<String>): ChangeResult = changeResult(
        HttpMethod.Post, "api/election/students/order/",
    ) {
        contentType(ContentType.Application.Json)
        setBody(ItmoApiJson.encodeToString(ListSerializer(String.serializer()), groupFlowIds))
    }

    override suspend fun getFlowGroupLimits(): Map<String, FlowLimit> = transport.result(
        MapSerializer(String.serializer(), FlowLimit.serializer()), HttpMethod.Get, "api/election/students/limits/flow_groups",
    )

    override suspend fun getFlowTimeline(flowId: Long): List<LocalDate> = transport.result(
        ListSerializer(LocalDate.serializer()), HttpMethod.Get, "api/election/students/schedule/flows/$flowId/timeline",
    )

    override suspend fun getFlowIntersections(flowIds: List<Long>): List<FlowIntersection> = transport.result(
        ListSerializer(FlowIntersection.serializer()), HttpMethod.Post, "api/election/students/schedule/flows/intersections",
    ) {
        contentType(ContentType.Application.Json)
        setBody(ItmoApiJson.encodeToString(ListSerializer(Long.serializer()), flowIds))
    }

    override suspend fun getCombinedSchedule(
        flowIds: List<Long>,
        dateStart: LocalDate,
        dateEnd: LocalDate,
    ): List<ElectionScheduleLesson> = transport.result(
        ListSerializer(ElectionScheduleLesson.serializer()), HttpMethod.Post, "api/election/students/schedule/combined",
    ) {
        parameter("date_start", dateStart.toQueryValue())
        parameter("date_end", dateEnd.toQueryValue())
        contentType(ContentType.Application.Json)
        setBody(ItmoApiJson.encodeToString(ListSerializer(Long.serializer()), flowIds))
    }

    private suspend fun changeResult(
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit,
    ): ChangeResult = readChangeResult(transport.resultElement(method, path, configure))

}
