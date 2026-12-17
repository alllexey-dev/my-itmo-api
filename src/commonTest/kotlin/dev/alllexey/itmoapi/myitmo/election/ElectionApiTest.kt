package dev.alllexey.itmoapi.myitmo.election

import dev.alllexey.itmoapi.testing.mockExchange
import dev.alllexey.itmoapi.core.*
import dev.alllexey.itmoapi.testing.fixture
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.time.Instant

class ElectionApiTest {
    @Test
    fun campaignRetainsStatusTimesAndAcademicSemester() = runTest {
        val campaign = mockExchange("/api/election/students/availability", fixture("election/availability.json")) {
            ElectionApiImpl(it).getElectionAvailability()
        }
        assertEquals(1, campaign.id)
        assertEquals("Open", campaign.status)
        assertEquals(Instant.parse("2026-01-04T21:00:00Z"), campaign.semesterStart)
        assertEquals(Instant.parse("2026-06-29T21:00:00Z"), campaign.semesterEnd)
        assertEquals(Instant.parse("2026-01-06T07:00:00Z"), campaign.dateStart)
        assertEquals(Instant.parse("2026-01-07T15:30:00Z"), campaign.dateEnd)
        assertEquals("10:00", campaign.timeStart)
        assertEquals("18:30", campaign.timeEnd)
        assertEquals("2025/2026", campaign.studyYear)
        assertEquals(101L, campaign.semesterId)
        assertEquals(2, campaign.semester)
    }

    @Test
    fun disciplinesRetainOpaqueGroupFlowAndCompatibility() = runTest {
        val discipline = mockExchange("/api/election/students/available_disciplines", fixture("election/disciplines.json")) {
            ElectionApiImpl(it).getAvailableDisciplines()
        }.single()
        assertEquals(11L, discipline.dcId)
        assertEquals(22L, discipline.discId)
        assertEquals(1L, discipline.langId)
        assertEquals("Synthetic Department", discipline.depName)
        assertEquals("Synthetic Discipline", discipline.discName)
        assertEquals("en", discipline.langCode)
        assertTrue(discipline.required)
        assertEquals("Synthetic description", discipline.description)
        assertEquals("SYN", discipline.depNameShort)
        assertEquals(listOf(23L, 24L), discipline.notCompatibleWith)
        assertEquals(AvailableDisciplineSemester(2, 1, "00a /+&?", "Available"), discipline.semesters.single())
    }

    @Test
    fun validationPostsOrderedOpaqueStringsAndRetainsAllRuleCounts() = runTest {
        val ids = listOf("00a /+&?", "00a /+&?", "000b")
        val validation = mockExchange("/api/election/students/group_flow_available_disciplines", fixture("election/validation.json"),
            method = HttpMethod.Post, body = "[\"00a /+&?\",\"00a /+&?\",\"000b\"]") {
            ElectionApiImpl(it).validateSelectedDisciplines(ids)
        }
        assertEquals(DisciplineSelectionValidation(listOf(22, 23), true, false, 1, 2, 3, true), validation)
    }

    @Test
    fun limitsKeepOpaqueKeysAndStudentCapacities() = runTest {
        val limits = mockExchange("/api/election/students/limits/flows", fixture("election/limits.json")) {
            ElectionApiImpl(it).getFlowLimits()
        }
        assertEquals(setOf("00a /+&?"), limits.keys)
        assertEquals(FlowLimit(20, 17, 3), limits.getValue("00a /+&?"))
        assertTrue(mockExchange("/api/election/students/limits/flows", fixture("election/empty-limits.json")) {
            ElectionApiImpl(it).getFlowLimits()
        }.isEmpty())
    }

    @Test
    fun orderedChainsRetainRecursiveModernFlowsWithoutDeprecatedModels() = runTest {
        val chain = mockExchange("/api/election/students/ordered_flow_chains", fixture("election/chains.json")) {
            ElectionApiImpl(it).getOrderedFlowChains()
        }.single()
        assertEquals("00a /+&?", chain.groupFlow)
        assertEquals(22L, chain.disciplineId)
        assertEquals("Synthetic Discipline", chain.disciplineName)
        val flow = chain.flows.single()
        assertEquals(101L, flow.id)
        assertEquals("Synthetic flow", flow.name)
        assertEquals(20L, flow.limitMax)
        assertEquals(listOf("Synthetic Teacher"), flow.teachers)
        assertEquals(1, flow.workType)
        assertTrue(flow.available)
        assertEquals(listOf(1, 3), flow.selections)
        assertEquals(ElectionFlow(102, "Alternative", null, emptyList(), emptyList(), 2, false, emptyList()), flow.variants.single())
    }

    @Test
    fun chosenFlowIdsKeepOrderAndEmptyCollectionsRemainEmpty() = runTest {
        assertEquals(listOf(101L, 102L), mockExchange("/api/election/students/chosen_flows", fixture("election/chosen.json")) {
            ElectionApiImpl(it).getChosenFlows()
        })
        for (path in listOf("available_disciplines", "ordered_flow_chains", "chosen_flows")) {
            val result = mockExchange("/api/election/students/$path", fixture("election/empty.json")) {
                val api = ElectionApiImpl(it)
                when (path) {
                    "available_disciplines" -> api.getAvailableDisciplines()
                    "ordered_flow_chains" -> api.getOrderedFlowChains()
                    else -> api.getChosenFlows()
                }
            }
            assertTrue(result.isEmpty())
        }
    }

    @Test
    fun orderChangeAndDisciplineSelectionPostExactJsonArraysAndReturnTheResultingFlows() = runTest {
        val flows = mockExchange("/api/election/students/order/change", fixture("election/change-flows.json"),
            method = HttpMethod.Post, body = "[101,102,101]") {
            ElectionApiImpl(it).changeSelectedFlows(listOf(101, 102, 101))
        }
        assertEquals(ChangeResult(1, "Synthetic flow", listOf(101L, 102L)), flows)
        val disciplines = mockExchange("/api/election/students/order/", fixture("election/change-disciplines.json"),
            method = HttpMethod.Post, body = "[\"00a /+&?\",\"000b\"]") {
            ElectionApiImpl(it).changeSelectedDisciplines(listOf("00a /+&?", "000b"))
        }
        assertEquals(ChangeResult(null, null, listOf(201L, 202L)), disciplines)
    }

    @Test
    fun anEmptyFlowListStaysEmptyAndDiffersFromNoList() = runTest {
        for (operation in listOf("change", "")) {
            val result = mockExchange("/api/election/students/order/$operation", fixture("election/change-absent.json"),
                method = HttpMethod.Post, body = "[]") {
                val api = ElectionApiImpl(it)
                if (operation == "change") api.changeSelectedFlows(emptyList()) else api.changeSelectedDisciplines(emptyList())
            }
            assertEquals(emptyList(), result.flows)
        }
    }

    @Test
    fun changeWritesReturnNoFlowListForNullOrUnexpectedResultsWithoutThrowing() = runTest {
        val expected = mapOf(
            "clear" to ChangeResult(),
            "order-object" to ChangeResult(),
            "order-array" to ChangeResult(),
            "order-scalar" to ChangeResult(),
            "change-unreadable-flows" to ChangeResult(),
        )
        for ((case, result) in expected) {
            for (operation in listOf("change", "")) {
                val actual = mockExchange("/api/election/students/order/$operation", fixture("election/$case.json"),
                    method = HttpMethod.Post, body = "[]") {
                    val api = ElectionApiImpl(it)
                    if (operation == "change") api.changeSelectedFlows(emptyList()) else api.changeSelectedDisciplines(emptyList())
                }
                assertEquals(result, actual, "$case on order/$operation")
                assertNull(actual.flows)
            }
        }
    }

    @Test
    fun clearAcceptsArbitraryObjectsArraysScalarsAndNullWithoutBody() = runTest {
        for (case in listOf("order-object", "order-array", "order-scalar", "clear")) {
            mockExchange("/api/election/students/order/clear", fixture("election/$case.json"), method = HttpMethod.Post, body = null) {
                ElectionApiImpl(it).clearAllSelectedFlows()
            }
        }
    }

    @Test
    fun flowGroupLimitsKeepGroupFlowKeysAndCapacities() = runTest {
        val limits = mockExchange("/api/election/students/limits/flow_groups", fixture("election/flow-group-limits.json")) {
            ElectionApiImpl(it).getFlowGroupLimits()
        }
        assertEquals(setOf("00a /+&?", "000b=="), limits.keys)
        assertEquals(FlowLimit(120, 45, 75), limits.getValue("00a /+&?"))
        assertEquals(FlowLimit(30, 30, 0), limits.getValue("000b=="))
        assertTrue(mockExchange("/api/election/students/limits/flow_groups", fixture("election/empty-limits.json")) {
            ElectionApiImpl(it).getFlowGroupLimits()
        }.isEmpty())
    }

    @Test
    fun flowTimelineKeepsWeekStartsInServerOrder() = runTest {
        val weeks = mockExchange("/api/election/students/schedule/flows/101/timeline", fixture("election/flow-timeline.json")) {
            ElectionApiImpl(it).getFlowTimeline(101)
        }
        assertEquals(listOf(LocalDate(2026, 2, 16), LocalDate(2026, 2, 2), LocalDate(2026, 3, 2)), weeks)
        assertTrue(mockExchange("/api/election/students/schedule/flows/102/timeline", fixture("election/empty.json")) {
            ElectionApiImpl(it).getFlowTimeline(102)
        }.isEmpty())
    }

    @Test
    fun intersectionsPostFlowIdsAndKeepEveryClashingOccurrence() = runTest {
        val clashes = mockExchange("/api/election/students/schedule/flows/intersections", fixture("election/intersections.json"),
            method = HttpMethod.Post, body = "[101,202]") {
            ElectionApiImpl(it).getFlowIntersections(listOf(101, 202))
        }
        assertEquals(2, clashes.size)
        val first = clashes.first()
        assertEquals(3, first.intersectionType)
        assertEquals("Занятия проводятся в одно время", first.intersectionName)
        assertEquals(
            FlowIntersectionLesson(101, Instant.parse("2026-02-04T06:50:00Z"), Instant.parse("2026-02-04T08:20:00Z")),
            first.flow1,
        )
        assertEquals(202L, first.flow2.id)
        assertEquals(Instant.parse("2026-02-18T06:50:00Z"), clashes.last().flow2.dateStart)
        assertTrue(mockExchange("/api/election/students/schedule/flows/intersections", fixture("election/empty.json"),
            method = HttpMethod.Post, body = "[]") {
            ElectionApiImpl(it).getFlowIntersections(emptyList())
        }.isEmpty())
    }

    @Test
    fun combinedSchedulePostsFlowIdsWithIsoDateRangeAndKeepsEmptyRoomsAndTeachers() = runTest {
        val range = mapOf("date_start" to listOf("2026-02-02"), "date_end" to listOf("2026-02-09"))
        val lessons = mockExchange("/api/election/students/schedule/combined", fixture("election/combined.json"),
            query = range, method = HttpMethod.Post, body = "[101,102]") {
            ElectionApiImpl(it).getCombinedSchedule(listOf(101, 102), LocalDate(2026, 2, 2), LocalDate(2026, 2, 9))
        }
        assertEquals(
            ElectionScheduleLesson(
                101, 22, "Synthetic Discipline ", Instant.parse("2026-02-04T06:50:00Z"), Instant.parse("2026-02-04T08:20:00Z"),
                1, 501, "1001", 13, "Synthetic street, 1", 900001, "Synthetic Teacher",
            ),
            lessons.first(),
        )
        val unassigned = lessons.last()
        assertEquals(102L, unassigned.flowId)
        assertEquals(3, unassigned.workTypeId)
        assertEquals(Instant.parse("2026-02-09T05:10:00Z"), unassigned.timeStart)
        assertEquals(listOf(0L, 0L, 0L), listOf(unassigned.roomId, unassigned.buildingId, unassigned.teacherId))
        assertEquals(listOf("", "", ""), listOf(unassigned.roomName, unassigned.buildingName, unassigned.teacherFio))
        assertTrue(mockExchange("/api/election/students/schedule/combined", fixture("election/empty.json"),
            query = range, method = HttpMethod.Post, body = "[]") {
            ElectionApiImpl(it).getCombinedSchedule(emptyList(), LocalDate(2026, 2, 2), LocalDate(2026, 2, 9))
        }.isEmpty())
    }

    @Test
    fun everyEndpointMapsHttp400Api100WithoutLosingServerCode() = runTest {
        val operations: List<Pair<String, suspend (ElectionApi) -> Unit>> = listOf(
            "availability" to { it.getElectionAvailability() },
            "available_disciplines" to { it.getAvailableDisciplines() },
            "group_flow_available_disciplines" to { it.validateSelectedDisciplines(emptyList()) },
            "limits/flows" to { it.getFlowLimits() },
            "ordered_flow_chains" to { it.getOrderedFlowChains() },
            "chosen_flows" to { it.getChosenFlows() },
            "order/change" to { it.changeSelectedFlows(emptyList()) },
            "order/clear" to { it.clearAllSelectedFlows() },
            "order/" to { it.changeSelectedDisciplines(emptyList()) },
            "limits/flow_groups" to { it.getFlowGroupLimits() },
            "schedule/flows/101/timeline" to { it.getFlowTimeline(101) },
            "schedule/flows/intersections" to { it.getFlowIntersections(emptyList()) },
            "schedule/combined" to { it.getCombinedSchedule(emptyList(), LocalDate(2026, 2, 2), LocalDate(2026, 2, 9)) },
        )
        for ((path, operation) in operations) {
            val post = path.startsWith("order/") || path.startsWith("group_flow") ||
                path == "schedule/flows/intersections" || path == "schedule/combined"
            val query = if (path == "schedule/combined") {
                mapOf("date_start" to listOf("2026-02-02"), "date_end" to listOf("2026-02-09"))
            } else {
                emptyMap()
            }
            val failure = assertFailsWith<MyItmoException.Api> {
                mockExchange("/api/election/students/$path", fixture("election/error.json"), query = query,
                    method = if (post) HttpMethod.Post else HttpMethod.Get,
                    body = if (post && path != "order/clear") "[]" else null, status = 400) {
                    operation(ElectionApiImpl(it))
                }
            }
            assertEquals(400, failure.status)
            assertEquals(100, failure.errorCode)
        }
    }
}
