package dev.alllexey.itmoapi.blocking

import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.myitmo.election.*
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate

/** Blocking view of [ElectionApi] for Java: each method waits for the result on the calling thread.
 * Dates are `java.time.LocalDate`. Do not call from an Android main thread.
 * Mirrors the interface method by method; `BlockingParityTest` fails when the two drift apart.
 */
public class BlockingElection internal constructor(private val api: ElectionApi) {
    /** Blocking [ElectionApi.getElectionAvailability]. */
    @Throws(MyItmoException::class)
    public fun getElectionAvailability(): ElectionAvailability = runBlocking { api.getElectionAvailability() }

    /** Blocking [ElectionApi.getAvailableDisciplines]. */
    @Throws(MyItmoException::class)
    public fun getAvailableDisciplines(): List<AvailableDiscipline> = runBlocking { api.getAvailableDisciplines() }

    /** Blocking [ElectionApi.validateSelectedDisciplines]. */
    @Throws(MyItmoException::class)
    public fun validateSelectedDisciplines(groupFlowIds: List<String>): DisciplineSelectionValidation =
        runBlocking { api.validateSelectedDisciplines(groupFlowIds) }

    /** Blocking [ElectionApi.getFlowLimits]. */
    @Throws(MyItmoException::class)
    public fun getFlowLimits(): Map<String, FlowLimit> = runBlocking { api.getFlowLimits() }

    /** Blocking [ElectionApi.getOrderedFlowChains]. */
    @Throws(MyItmoException::class)
    public fun getOrderedFlowChains(): List<ElectionFlowChain> = runBlocking { api.getOrderedFlowChains() }

    /** Blocking [ElectionApi.getChosenFlows]. */
    @Throws(MyItmoException::class)
    public fun getChosenFlows(): List<Long> = runBlocking { api.getChosenFlows() }

    /** Blocking [ElectionApi.changeSelectedFlows]. */
    @Throws(MyItmoException::class)
    public fun changeSelectedFlows(flowIds: List<Long>): ChangeResult = runBlocking { api.changeSelectedFlows(flowIds) }

    /** Blocking [ElectionApi.clearAllSelectedFlows]. */
    @Throws(MyItmoException::class)
    public fun clearAllSelectedFlows(): Unit = runBlocking { api.clearAllSelectedFlows() }

    /** Blocking [ElectionApi.changeSelectedDisciplines]. */
    @Throws(MyItmoException::class)
    public fun changeSelectedDisciplines(groupFlowIds: List<String>): ChangeResult =
        runBlocking { api.changeSelectedDisciplines(groupFlowIds) }

    /** Blocking [ElectionApi.getFlowGroupLimits]. */
    @Throws(MyItmoException::class)
    public fun getFlowGroupLimits(): Map<String, FlowLimit> = runBlocking { api.getFlowGroupLimits() }

    /** Blocking [ElectionApi.getFlowTimeline]; the week-start Mondays as `java.time.LocalDate`, in server order. */
    @Throws(MyItmoException::class)
    public fun getFlowTimeline(flowId: Long): List<LocalDate> =
        runBlocking { api.getFlowTimeline(flowId).map { it.toJavaLocalDate() } }

    /** Blocking [ElectionApi.getFlowIntersections]. */
    @Throws(MyItmoException::class)
    public fun getFlowIntersections(flowIds: List<Long>): List<FlowIntersection> =
        runBlocking { api.getFlowIntersections(flowIds) }

    /** Blocking [ElectionApi.getCombinedSchedule]. */
    @Throws(MyItmoException::class)
    public fun getCombinedSchedule(flowIds: List<Long>, dateStart: LocalDate, dateEnd: LocalDate): List<ElectionScheduleLesson> =
        runBlocking { api.getCombinedSchedule(flowIds, dateStart.toKotlinLocalDate(), dateEnd.toKotlinLocalDate()) }
}
