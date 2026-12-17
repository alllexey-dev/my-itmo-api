package dev.alllexey.itmoapi.testing

import dev.alllexey.itmoapi.bars.model.Discipline
import dev.alllexey.itmoapi.bars.model.GroupOrFlow
import dev.alllexey.itmoapi.bars.model.Setting
import dev.alllexey.itmoapi.bars.model.StudentJournal
import dev.alllexey.itmoapi.bars.model.User
import dev.alllexey.itmoapi.core.CountWrapper
import dev.alllexey.itmoapi.core.DataResponse
import dev.alllexey.itmoapi.core.IdValuePair
import dev.alllexey.itmoapi.core.ItmoApiJson
import dev.alllexey.itmoapi.core.ResultResponse
import dev.alllexey.itmoapi.core.SimpleResponse
import dev.alllexey.itmoapi.myitmo.booking.BookingRoom
import dev.alllexey.itmoapi.myitmo.booking.BookingRoomCategory
import dev.alllexey.itmoapi.myitmo.booking.BookingRoomGroup
import dev.alllexey.itmoapi.myitmo.booking.BookingStatus
import dev.alllexey.itmoapi.myitmo.booking.BookingUserStatus
import dev.alllexey.itmoapi.myitmo.booking.CreatedBookingWire
import dev.alllexey.itmoapi.myitmo.booking.MyRoomBookings
import dev.alllexey.itmoapi.myitmo.booking.RoomOccupancy
import dev.alllexey.itmoapi.myitmo.dormitory.DormitoryContract
import dev.alllexey.itmoapi.myitmo.dormitory.DormitoryContractPeriod
import dev.alllexey.itmoapi.myitmo.dormitory.DormitoryDocument
import dev.alllexey.itmoapi.myitmo.dormitory.DormitoryStatus
import dev.alllexey.itmoapi.myitmo.election.AvailableDiscipline
import dev.alllexey.itmoapi.myitmo.election.ChangeResult
import dev.alllexey.itmoapi.myitmo.election.DisciplineSelectionValidation
import dev.alllexey.itmoapi.myitmo.election.ElectionAvailability
import dev.alllexey.itmoapi.myitmo.election.ElectionFlowChain
import dev.alllexey.itmoapi.myitmo.election.ElectionScheduleLesson
import dev.alllexey.itmoapi.myitmo.election.FlowIntersection
import dev.alllexey.itmoapi.myitmo.election.FlowLimit
import dev.alllexey.itmoapi.myitmo.finances.ScholarshipAssignmentListSerializer
import dev.alllexey.itmoapi.myitmo.finances.ScholarshipPayout
import dev.alllexey.itmoapi.myitmo.finances.ScholarshipTotal
import dev.alllexey.itmoapi.myitmo.finances.TuitionContract
import dev.alllexey.itmoapi.myitmo.finances.TuitionPaymentContract
import dev.alllexey.itmoapi.myitmo.personalities.Personality
import dev.alllexey.itmoapi.myitmo.personalities.PersonalityMin
import dev.alllexey.itmoapi.myitmo.qr.QrData
import dev.alllexey.itmoapi.myitmo.recordbook.ControlEntry
import dev.alllexey.itmoapi.myitmo.recordbook.RecordBookEntry
import dev.alllexey.itmoapi.myitmo.recordbook.Specialization
import dev.alllexey.itmoapi.myitmo.requests.RequestCategory
import dev.alllexey.itmoapi.myitmo.requests.RequestDetails
import dev.alllexey.itmoapi.myitmo.requests.RequestFormUpdate
import dev.alllexey.itmoapi.myitmo.requests.RequestOption
import dev.alllexey.itmoapi.myitmo.requests.RequestSendResult
import dev.alllexey.itmoapi.myitmo.requests.RequestSummary
import dev.alllexey.itmoapi.myitmo.requests.RequestTemplate
import dev.alllexey.itmoapi.myitmo.requests.RequestUploadedFile
import dev.alllexey.itmoapi.myitmo.requests.RequestV2Category
import dev.alllexey.itmoapi.myitmo.schedule.ExtendedTimeSlot
import dev.alllexey.itmoapi.myitmo.schedule.Schedule
import dev.alllexey.itmoapi.myitmo.sport.ChosenSportSection
import dev.alllexey.itmoapi.myitmo.sport.SportAttempts
import dev.alllexey.itmoapi.myitmo.sport.SportDebt
import dev.alllexey.itmoapi.myitmo.sport.SportExternat
import dev.alllexey.itmoapi.myitmo.sport.SportFilters
import dev.alllexey.itmoapi.myitmo.sport.SportHealthLevelResponse
import dev.alllexey.itmoapi.myitmo.sport.SportProject
import dev.alllexey.itmoapi.myitmo.sport.SportSchedule
import dev.alllexey.itmoapi.myitmo.sport.SportScore
import dev.alllexey.itmoapi.myitmo.sport.SportSelection
import dev.alllexey.itmoapi.myitmo.sport.SportSemester
import dev.alllexey.itmoapi.myitmo.sport.SportSemesterOption
import dev.alllexey.itmoapi.myitmo.sport.SportSignLimit
import dev.alllexey.itmoapi.myitmo.sport.TimeSlot
import dev.alllexey.itmoapi.myitmo.studyplan.StudyPlan
import dev.alllexey.itmoapi.myitmo.studyplan.StudyPlanPrograms
import dev.alllexey.itmoapi.myitmo.system.DashboardItem
import dev.alllexey.itmoapi.myitmo.system.MenuResponse
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every endpoint fixture decodes into its 2.x model; codec, error and ITMO.ID fixtures have dedicated tests. */
class FixtureDecodeTest {
    private val untyped = ResultResponse.serializer(JsonElement.serializer().nullable)
    private val models: Map<String, KSerializer<*>> = buildMap {
        put("bars/user.json", User.serializer())
        put("bars/config.json", ListSerializer(Setting.serializer()))
        put("bars/setting.json", Setting.serializer())
        for (name in listOf("disciplines", "empty-disciplines")) put("bars/$name.json", ListSerializer(Discipline.serializer()))
        for (name in listOf("groups", "empty-groups")) put("bars/$name.json", ListSerializer(GroupOrFlow.serializer()))
        for (name in listOf("journal", "empty-journal")) put("bars/$name.json", StudentJournal.serializer())

        put("booking/groups.json", ResultResponse.serializer(ListSerializer(BookingRoomGroup.serializer())))
        put("booking/categories.json", ResultResponse.serializer(ListSerializer(BookingRoomCategory.serializer())))
        for (name in listOf("rooms", "search", "empty")) {
            put("booking/$name.json", ResultResponse.serializer(ListSerializer(BookingRoom.serializer())))
        }
        put("booking/room-bookings.json", ResultResponse.serializer(ListSerializer(RoomOccupancy.serializer())))
        for (name in listOf("user-status", "user-status-empty", "user-status-no-phone")) {
            put("booking/$name.json", ResultResponse.serializer(BookingUserStatus.serializer()))
        }
        for (name in listOf("my", "my-empty")) put("booking/$name.json", ResultResponse.serializer(MyRoomBookings.serializer()))
        put("booking/statuses.json", ResultResponse.serializer(ListSerializer(BookingStatus.serializer())))
        put("booking/create.json", ResultResponse.serializer(ListSerializer(CreatedBookingWire.serializer())))
        put("booking/popular-events.json", ResultResponse.serializer(ListSerializer(String.serializer())))
        for (name in listOf("cancel", "error")) put("booking/$name.json", untyped)
        // The refusal envelopes have a string error_code, which ResultResponse does not model.
        for (name in listOf("create-too-late", "create-too-early", "create-server-error", "cancel-already")) {
            put("booking/$name.json", JsonElement.serializer())
        }

        for (name in listOf("status", "status-queue", "status-empty", "error")) {
            put("dormitory/$name.json", ResultResponse.serializer(DormitoryStatus.serializer()))
        }
        for (name in listOf("periods", "periods-empty")) {
            put("dormitory/$name.json", ResultResponse.serializer(ListSerializer(DormitoryContractPeriod.serializer())))
        }
        for (name in listOf("contracts", "contracts-empty")) {
            put("dormitory/$name.json", ResultResponse.serializer(ListSerializer(DormitoryContract.serializer())))
        }
        for (name in listOf("documents", "documents-empty")) {
            put("dormitory/$name.json", ResultResponse.serializer(ListSerializer(DormitoryDocument.serializer())))
        }

        put("election/availability.json", ResultResponse.serializer(ElectionAvailability.serializer()))
        for (name in listOf("disciplines", "empty")) {
            put("election/$name.json", ResultResponse.serializer(ListSerializer(AvailableDiscipline.serializer())))
        }
        put("election/validation.json", ResultResponse.serializer(DisciplineSelectionValidation.serializer()))
        for (name in listOf("limits", "empty-limits", "flow-group-limits")) {
            put("election/$name.json", ResultResponse.serializer(MapSerializer(String.serializer(), FlowLimit.serializer())))
        }
        put("election/chains.json", ResultResponse.serializer(ListSerializer(ElectionFlowChain.serializer())))
        put("election/chosen.json", ResultResponse.serializer(ListSerializer(Long.serializer())))
        put("election/flow-timeline.json", ResultResponse.serializer(ListSerializer(LocalDate.serializer())))
        put("election/intersections.json", ResultResponse.serializer(ListSerializer(FlowIntersection.serializer())))
        put("election/combined.json", ResultResponse.serializer(ListSerializer(ElectionScheduleLesson.serializer())))
        for (name in listOf("change-unreadable-flows", "clear", "order-object", "order-array", "order-scalar", "error")) {
            put("election/$name.json", untyped)
        }
        for (name in listOf("change-flows", "change-disciplines", "change-absent")) {
            put("election/$name.json", ResultResponse.serializer(ChangeResult.serializer()))
        }

        for (name in listOf("totals", "empty", "error")) {
            put("finances/$name.json", ResultResponse.serializer(ListSerializer(ScholarshipTotal.serializer())))
        }
        for (name in listOf("payouts", "payouts-absence")) {
            put("finances/$name.json", ResultResponse.serializer(ListSerializer(ScholarshipPayout.serializer())))
        }
        for (name in listOf("assignments", "assignments-tolerant", "assignments-object")) {
            put("finances/$name.json", ResultResponse.serializer(ScholarshipAssignmentListSerializer))
        }
        for (name in listOf("tuition-available", "tuition-unavailable")) {
            put("finances/$name.json", ResultResponse.serializer(Boolean.serializer()))
        }
        put("finances/tuition-contracts.json", ResultResponse.serializer(ListSerializer(TuitionContract.serializer())))
        put("finances/tuition-payments.json", ResultResponse.serializer(ListSerializer(TuitionPaymentContract.serializer())))
        put("finances/null-result.json", ResultResponse.serializer(ListSerializer(TuitionPaymentContract.serializer())))
        for (name in listOf("person", "student", "employee", "service", "missing-person")) {
            put("personalities/$name.json", ResultResponse.serializer(Personality.serializer()))
        }
        for (name in listOf("search", "search-empty")) {
            put("personalities/$name.json", ResultResponse.serializer(CountWrapper.serializer(ListSerializer(PersonalityMin.serializer()))))
        }
        put("qr/pass.json", SimpleResponse.serializer(QrData.serializer()))

        for (name in listOf("record-book", "absence", "empty")) {
            put("recordbook/$name.json", ResultResponse.serializer(ListSerializer(RecordBookEntry.serializer())))
        }
        put("recordbook/specializations.json", ResultResponse.serializer(ListSerializer(Specialization.serializer())))
        put("recordbook/controls.json", ResultResponse.serializer(ListSerializer(ControlEntry.serializer())))
        for (name in listOf("my", "empty", "error")) {
            put("requests/$name.json", ResultResponse.serializer(ListSerializer(RequestSummary.serializer())))
        }
        put("requests/catalog.json", ResultResponse.serializer(ListSerializer(RequestCategory.serializer())))
        for (name in listOf("template", "template-closed", "template-blocks")) put("requests/$name.json", ResultResponse.serializer(RequestTemplate.serializer()))
        put("requests/dictionary.json", ResultResponse.serializer(ListSerializer(RequestOption.serializer())))
        for (name in listOf("form-update", "form-update-null", "form-update-error")) {
            put("requests/$name.json", ResultResponse.serializer(RequestFormUpdate.serializer()))
        }
        for (name in listOf("details", "details-in-progress", "details-file-field", "details-files")) {
            put("requests/$name.json", ResultResponse.serializer(RequestDetails.serializer()))
        }
        for (name in listOf("send", "send-invalid", "send-invalid-blocks")) {
            put("requests/$name.json", ResultResponse.serializer(RequestSendResult.serializer()))
        }
        put("requests/cancel.json", untyped)
        put("requests/upload.json", ResultResponse.serializer(RequestUploadedFile.serializer()))
        put("requests/forms-v2.json", ResultResponse.serializer(ListSerializer(RequestV2Category.serializer())))
        for (name in listOf("personal", "teacher", "empty", "error")) {
            put("schedule/$name.json", DataResponse.serializer(ListSerializer(Schedule.serializer())))
        }
        put("schedule/time-slots.json", DataResponse.serializer(ListSerializer(ExtendedTimeSlot.serializer())))

        put("sport/time-slots.json", ResultResponse.serializer(ListSerializer(TimeSlot.serializer())))
        put("sport/filters.json", ResultResponse.serializer(SportFilters.serializer()))
        for (name in listOf("schedule", "external-venue", "wrong-end-date", "empty", "calendar", "calendar-empty")) {
            put("sport/$name.json", ResultResponse.serializer(ListSerializer(SportSchedule.serializer())))
        }
        for (name in listOf("score", "score-empty")) put("sport/$name.json", ResultResponse.serializer(SportScore.serializer()))
        put("sport/attempts.json", ResultResponse.serializer(SportAttempts.serializer()))
        put("sport/semesters.json", ResultResponse.serializer(ListSerializer(SportSemesterOption.serializer())))
        put("sport/current-semester.json", ResultResponse.serializer(SportSemester.serializer()))
        for (name in listOf("limits", "limits-empty")) {
            put("sport/$name.json", ResultResponse.serializer(MapSerializer(Long.serializer(), MapSerializer(Long.serializer(), SportSignLimit.serializer()))))
        }
        put("sport/chosen.json", ResultResponse.serializer(ListSerializer(ChosenSportSection.serializer())))
        for (name in listOf("lessons", "sign-in-error", "sign-in-full", "sign-out", "sign-out-error")) {
            put("sport/$name.json", ResultResponse.serializer(ListSerializer(Long.serializer())))
        }
        for (name in listOf("sport-types", "sport-types-empty")) {
            put("sport/$name.json", ResultResponse.serializer(ListSerializer(IdValuePair.serializer())))
        }
        for (name in listOf("sign-attempts", "sign-attempts-zero", "remaining-error")) {
            put("sport/$name.json", ResultResponse.serializer(Int.serializer()))
        }
        for (name in listOf("debt", "debt-none")) put("sport/$name.json", ResultResponse.serializer(SportDebt.serializer()))
        for (name in listOf("externat", "externat-declined", "externat-none")) {
            put("sport/$name.json", ResultResponse.serializer(SportExternat.serializer()))
        }
        put("sport/health-level.json", ResultResponse.serializer(SportHealthLevelResponse.serializer()))
        for (name in listOf("selections", "selections-empty")) {
            put("sport/$name.json", ResultResponse.serializer(ListSerializer(SportSelection.serializer())))
        }
        for (name in listOf("projects", "projects-empty")) {
            put("sport/$name.json", ResultResponse.serializer(ListSerializer(SportProject.serializer())))
        }

        for (name in listOf("programs", "empty-programs")) put("studyplan/$name.json", ResultResponse.serializer(StudyPlanPrograms.serializer()))
        for (name in listOf("study-plan", "absence")) put("studyplan/$name.json", ResultResponse.serializer(StudyPlan.serializer()))
        for (name in listOf("dashboard", "empty-dashboard")) {
            put("system/$name.json", ResultResponse.serializer(ListSerializer(DashboardItem.serializer())))
        }
        for (name in listOf("items", "services", "empty-menu", "error")) put("system/$name.json", ResultResponse.serializer(MenuResponse.serializer()))
    }

    @Test
    fun everyEndpointFixtureHasAModel() {
        val dedicated = setOf("core", "errors", "itmoid")
        val endpointFixtures = fixturePaths().filter { it.substringBefore('/') !in dedicated }.toSet()
        assertEquals(endpointFixtures, models.keys)
    }

    @Test
    fun everyEndpointFixtureDecodesIntoItsModel() {
        for ((path, serializer) in models) {
            val decoded = runCatching { ItmoApiJson.decodeFromString(serializer, fixture(path)) }
            assertTrue(decoded.isSuccess, "Fixture does not decode: $path")
        }
    }
}
