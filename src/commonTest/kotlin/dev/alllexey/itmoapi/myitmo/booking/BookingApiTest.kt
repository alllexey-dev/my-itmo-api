package dev.alllexey.itmoapi.myitmo.booking

import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.testing.fixture
import dev.alllexey.itmoapi.testing.mockExchange
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.*
import kotlin.time.Instant

class BookingApiTest {
    @Test
    fun groupsKeepIdNameAndTheUnconfirmedFlag() = runTest {
        val groups = mockExchange("/api/booking/dictionary/rooms/groups", fixture("booking/groups.json")) {
            val api: BookingApi = BookingApiImpl(it)
            api.getRoomGroups()
        }
        assertEquals(
            listOf(
                BookingRoomGroup(9101, "Синтетические коворкинги", true),
                BookingRoomGroup(9102, "Синтетические аудитории", false),
            ),
            groups,
        )
        assertTrue(mockExchange("/api/booking/dictionary/rooms/groups", fixture("booking/empty.json")) {
            BookingApiImpl(it).getRoomGroups()
        }.isEmpty())
    }

    @Test
    fun categoriesOfAGroupKeepTheHorizonWithANullBound() = runTest {
        val categories = mockExchange(
            "/api/booking/dictionary/rooms/categories", fixture("booking/categories.json"), mapOf("groupId" to listOf("9101")),
        ) { BookingApiImpl(it).getRoomCategories(9101) }
        assertEquals(
            listOf(
                BookingRoomCategory(9201, "Синтетический корпус", minDays = 0, maxDays = 14),
                BookingRoomCategory(9202, "Синтетический зал", minDays = 3, maxDays = null),
            ),
            categories,
        )
    }

    @Test
    fun roomsKeepCapacityEquipmentAndToleratePartialRooms() = runTest {
        val (full, partial) = mockExchange(
            "/api/booking/rooms/roomsInCategory", fixture("booking/rooms.json"), mapOf("categoryId" to listOf("9201")),
        ) { BookingApiImpl(it).getRoomsInCategory(9201) }
        assertEquals(9301, full.roomId)
        assertEquals("Синтетический коворкинг", full.roomName)
        assertEquals("0001", full.roomNumber)
        assertEquals(9401, full.buildingId)
        assertEquals("Тестовая ул., 1", full.address)
        assertEquals("3", full.floor)
        assertEquals("42", full.area)
        assertEquals(1, full.minCapacity)
        assertEquals(8, full.maxCapacity)
        assertEquals(0, full.minBookingDays)
        assertEquals(7, full.maxBookingDays)
        assertEquals(listOf(BookingEquipment(9501, "Синтетический проектор", 1)), full.equipment)
        assertEquals("https://example.invalid/room.jpg", full.photoLink)
        assertEquals("https://example.invalid/room-small.jpg", full.photoLinkSmall)
        // The category nested in a room carries no horizon; it is in getRoomCategories.
        assertEquals(BookingRoomCategory(9201, "Синтетический корпус", null, null), full.category)
        assertEquals(BookingRoomGroup(9101, "Синтетические коворкинги", true), full.group)

        assertNull(partial.buildingId)
        assertNull(partial.floor)
        assertNull(partial.area)
        assertNull(partial.minCapacity)
        assertNull(partial.maxCapacity)
        assertEquals(emptyList(), partial.equipment)
        assertEquals("", partial.photoLink)
        assertEquals(BookingRoomCategory(9201, "Синтетический корпус", null, null), partial.category)
    }

    @Test
    fun roomsInCategoryServerErrorIsAnHttpFailure() = runTest {
        val failure = assertFailsWith<MyItmoException.Http> {
            mockExchange("/api/booking/rooms/roomsInCategory", "{}", mapOf("categoryId" to listOf("9201")), status = 500) {
                BookingApiImpl(it).getRoomsInCategory(9201)
            }
        }
        assertEquals(500, failure.status)
    }

    @Test
    fun roomBookingsSendDateAndRepeatedStatusesAndKeepOwnersOutOfToString() = runTest {
        val query = mapOf("categoryId" to listOf("9201"), "date" to listOf("2026-09-01"), "status" to listOf("1", "2", "5", "6", "8"))
        val rooms = mockExchange("/api/booking/rooms/roomBookings", fixture("booking/room-bookings.json"), query) {
            BookingApiImpl(it).getRoomBookings(9201, LocalDate(2026, 9, 1), listOf(1, 2, 5, 6, 8))
        }
        assertEquals(listOf(9301L, 9302L), rooms.map { it.roomId })
        assertEquals("0001", rooms[0].roomNumber)
        assertTrue(rooms[1].bookings.isEmpty())
        val (owned, anonymous) = rooms[0].bookings
        assertEquals(9601, owned.bookingId)
        assertEquals("Синтетическая встреча", owned.bookingName)
        assertEquals(Instant.parse("2026-09-01T07:00:00Z"), owned.start)
        assertEquals(Instant.parse("2026-09-01T08:30:00Z"), owned.end)
        assertEquals(100001, owned.ownerIsu)
        assertEquals("Тестов Тест Тестович", owned.ownerFio)
        assertEquals(BookingStatus(1, "Согласована"), owned.status)
        assertFalse("100001" in owned.toString() || "Тестов" in owned.toString(), "Owner must stay out of toString")
        assertEquals(Instant.parse("2026-08-31T19:00:00Z"), anonymous.start)
        assertNull(anonymous.ownerIsu)
        assertNull(anonymous.ownerFio)
    }

    @Test
    fun roomBookingsWithoutStatusesSendNoStatus() = runTest {
        val query = mapOf("categoryId" to listOf("9201"), "date" to listOf("2026-09-01"))
        assertTrue(mockExchange("/api/booking/rooms/roomBookings", fixture("booking/empty.json"), query) {
            BookingApiImpl(it).getRoomBookings(9201, LocalDate(2026, 9, 1), emptyList())
        }.isEmpty())
    }

    @Test
    fun searchByNameReturnsRoomsWithGroupAndCategory() = runTest {
        val room = mockExchange("/api/booking/rooms/byName", fixture("booking/search.json"), mapOf("search" to listOf("коворкинг 0001"))) {
            BookingApiImpl(it).searchRooms("коворкинг 0001")
        }.single()
        assertEquals(9301, room.roomId)
        assertEquals("Синтетический коворкинг", room.roomName)
        assertEquals(9101, room.group?.groupId)
        assertEquals(BookingRoomCategory(9201, "Синтетический корпус"), room.category)
        assertNull(room.maxCapacity)
        assertTrue(mockExchange("/api/booking/rooms/byName", fixture("booking/empty.json"), mapOf("search" to listOf("нет"))) {
            BookingApiImpl(it).searchRooms("нет")
        }.isEmpty())
    }

    @Test
    fun userStatusKeepsThePhoneAndANullResultIsNull() = runTest {
        val status = mockExchange("/api/booking/users/status", fixture("booking/user-status.json")) {
            BookingApiImpl(it).getUserStatus()
        }
        assertEquals("+79000000000", status?.phoneNumber)
        assertEquals("+7 (900) 000-00-00", NewRoomBooking.formatPhone(status!!.phoneNumber!!))
        assertFalse("900" in status.toString())
        assertNull(mockExchange("/api/booking/users/status", fixture("booking/user-status-empty.json")) {
            BookingApiImpl(it).getUserStatus()
        })
        assertEquals(BookingUserStatus(null), mockExchange("/api/booking/users/status", fixture("booking/user-status-no-phone.json")) {
            BookingApiImpl(it).getUserStatus()
        })
    }

    @Test
    fun myBookingsKeepRoomTimesStatusAndOwner() = runTest {
        val mine = mockExchange("/api/booking/bookings/my", fixture("booking/my.json")) {
            BookingApiImpl(it).getMyBookings()
        }
        assertEquals(2, mine.count)
        val booking = mine.bookings.last()
        assertEquals(9701, booking.bookingId)
        assertEquals(Instant.parse("2026-09-02T09:00:00Z"), booking.start)
        assertEquals(Instant.parse("2026-09-02T10:00:00Z"), booking.end)
        assertEquals("Синтетическая бронь", booking.name)
        assertEquals(4, booking.participants)
        assertEquals(100002, booking.ownerIsu)
        assertEquals("Тестова Тестина Тестовна", booking.ownerFio)
        assertEquals("+7 (900) 000-00-00", booking.contactPhone)
        assertNull(booking.additionalInfo)
        assertEquals(BookedRoom(9301, "Синтетический коворкинг", "0001", "Тестовая ул., 1", null, null), booking.room)
        assertEquals(BookingStatus(2, "Отправлена"), booking.status)
        assertEquals(BookingStatus(7, "Отменена"), mine.bookings.first().status)
        assertEquals(BookingRoomCategory(9201, "Синтетический корпус"), booking.category)
        assertEquals(9401, booking.buildingId)
        assertNull(booking.passwordForRoom)
        assertNull(booking.linkToVirtualRoom)
        val text = booking.toString()
        assertFalse("Тестова" in text || "900" in text, "Personal data must stay out of toString")
        assertEquals(listOf(BookingCoBooker(100003, "Тестов Соорганизатор Тестович")), booking.coBookers)
        assertTrue(mine.bookings.first().coBookers.isEmpty())
        assertFalse("100003" in text || "Соорганизатор" in text || "100003" in booking.coBookers.single().toString())

        val empty = mockExchange("/api/booking/bookings/my", fixture("booking/my-empty.json")) {
            BookingApiImpl(it).getMyBookings()
        }
        assertEquals(MyRoomBookings(0, emptyList()), empty)
    }

    @Test
    fun statusDictionaryHasEveryStatus() = runTest {
        val statuses = mockExchange("/api/booking/bookings/statuses", fixture("booking/statuses.json")) {
            BookingApiImpl(it).getBookingStatuses()
        }
        assertEquals((1..8).toList(), statuses.map { it.statusId })
        assertEquals("Отменена", statuses[6].statusName)
    }

    private fun body(
        name: String = "Синтетика",
        comment: String = "",
        participants: Int = 1,
        start: String = "2026-09-02 08:00",
        end: String = "2026-09-02 09:00",
        roomId: Long = 9301,
        coBookers: String = "[]",
        equipment: String = "[]",
        techSupport: Boolean = false,
    ) = """[{"name":"$name","additional_info":"$comment","participants":$participants,""" +
        """"contact_phone":"+7 (900) 000-00-00","event_id":null,"co_bookers":$coBookers,""" +
        """"start_datetime":"$start","end_datetime":"$end","room_id":$roomId,""" +
        """"equipment":$equipment,"tech_support":$techSupport}]"""

    private val simple = NewRoomBooking(
        9301, "Синтетика", 1, "+7 (900) 000-00-00", LocalDateTime(2026, 9, 2, 8, 0), LocalDateTime(2026, 9, 2, 9, 0),
    )

    @Test
    fun createPostsAnArrayWithOneBookingInMoscowMinutesAndReturnsTheNewId() = runTest {
        val booking = NewRoomBooking(
            roomId = 9301,
            name = "Синтетическая бронь",
            participants = 4,
            contactPhone = "+7 (900) 000-00-00",
            start = LocalDateTime(2026, 9, 2, 12, 0, 30),
            end = LocalDateTime(2026, 9, 2, 13, 0),
        )
        assertFalse("900" in booking.toString())
        val expected = body("Синтетическая бронь", participants = 4, start = "2026-09-02 12:00", end = "2026-09-02 13:00")
        val created = mockExchange("/api/booking/bookings/", fixture("booking/create.json"), method = HttpMethod.Post, body = expected) {
            BookingApiImpl(it).createBooking(booking)
        }
        assertEquals(CreateBookingResult.Created(bookingId = 9702, statusId = 2), created)
    }

    @Test
    fun createWithACommentCoBookersEquipmentAndTechSupport() = runTest {
        val expected = body(
            comment = "Синтетический комментарий",
            start = "2026-09-02 08:00",
            end = "2026-09-02 08:30",
            roomId = 9302,
            coBookers = "[100003,100004]",
            equipment = """[{"equipment_id":9501,"equipment_name":"Синтетический проектор","count":1}]""",
            techSupport = true,
        )
        val booking = NewRoomBooking(
            9302, "Синтетика", 1, "+7 (900) 000-00-00", LocalDateTime(2026, 9, 2, 8, 0), LocalDateTime(2026, 9, 2, 8, 30),
            additionalInfo = "Синтетический комментарий",
            coBookers = listOf(100003, 100004),
            equipment = listOf(BookingEquipment(9501, "Синтетический проектор", 1)),
            techSupport = true,
        )
        assertFalse("100003" in booking.toString(), "Co-bookers must stay out of toString")
        mockExchange("/api/booking/bookings/", fixture("booking/create.json"), method = HttpMethod.Post, body = expected) {
            BookingApiImpl(it).createBooking(booking)
        }
    }

    @Test
    fun createReadsTheStartDateRefusalsOnHttp500() = runTest {
        for ((name, result) in listOf("too-late" to CreateBookingResult.TooLate, "too-early" to CreateBookingResult.TooEarly)) {
            assertEquals(result, mockExchange(
                "/api/booking/bookings/", fixture("booking/create-$name.json"), method = HttpMethod.Post, body = body(), status = 500,
            ) { BookingApiImpl(it).createBooking(simple) })
        }
    }

    @Test
    fun createKeepsOtherServerErrorsAsHttpFailures() = runTest {
        val cases = listOf(
            fixture("booking/create-server-error.json") to 500,
            "{}" to 500,
            "not json" to 500,
            // The known details only count on HTTP 500.
            fixture("booking/create-too-late.json") to 502,
        )
        for ((response, status) in cases) {
            val failure = assertFailsWith<MyItmoException.Http> {
                mockExchange("/api/booking/bookings/", response, method = HttpMethod.Post, body = body(), status = status) {
                    BookingApiImpl(it).createBooking(simple)
                }
            }
            assertEquals(status, failure.status)
            assertFalse("synthetic" in failure.toString() || "too late" in failure.toString())
        }
    }

    @Test
    fun createRefusalEnvelopeIsAnApiError() = runTest {
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/booking/bookings/", fixture("booking/error.json"), method = HttpMethod.Post, body = body(), status = 400) {
                BookingApiImpl(it).createBooking(simple)
            }
        }
        assertEquals(400, failure.status)
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun createWithoutAnEntryIsEmpty() = runTest {
        assertFailsWith<MyItmoException.Empty> {
            mockExchange("/api/booking/bookings/", fixture("booking/empty.json"), method = HttpMethod.Post, body = body()) {
                BookingApiImpl(it).createBooking(simple)
            }
        }
    }

    @Test
    fun updatePatchesAnArrayWithTheBookingIdAndTheEventNameTwice() = runTest {
        val expected = """[{"booking_id":9701,"room_id":9301,"start_datetime":"2026-09-02 08:00",""" +
            """"end_datetime":"2026-09-02 09:00","event_name":"Синтетика","name":"Синтетика","participants":1,""" +
            """"contact_phone":"+7 (900) 000-00-00","additional_info":"","co_bookers":[100003],"equipment":[],""" +
            """"tech_support":false}]"""
        val booking = simple.copy(coBookers = listOf(100003))
        // The PATCH answer was never seen: any success envelope is accepted, whatever its result.
        for (response in listOf(fixture("booking/cancel.json"), """{"error_code":null,"error_message":null,"result":{"x":1}}""")) {
            mockExchange("/api/booking/bookings/", response, method = HttpMethod.Patch, body = expected) {
                BookingApiImpl(it).updateBooking(9701, booking)
            }
        }
        assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/booking/bookings/", fixture("booking/error.json"), method = HttpMethod.Patch, body = expected) {
                BookingApiImpl(it).updateBooking(9701, booking)
            }
        }
    }

    @Test
    fun popularEventNamesSendTheCount() = runTest {
        val names = mockExchange("/api/booking/users/event/mostPopular", fixture("booking/popular-events.json"), mapOf("counts" to listOf("5"))) {
            BookingApiImpl(it).getPopularEventNames(5)
        }
        assertEquals(listOf("Синтетическая встреча", "Синтетический семинар"), names)
        assertTrue(mockExchange("/api/booking/users/event/mostPopular", fixture("booking/empty.json"), mapOf("counts" to listOf("2"))) {
            BookingApiImpl(it).getPopularEventNames(2)
        }.isEmpty())
    }

    @Test
    fun formatPhoneMakesTheFormOfTheSite() {
        val formatted = "+7 (900) 123-45-67"
        for (phone in listOf("+79001234567", "89001234567", "9001234567", formatted, "+7 900 123 45 67")) {
            assertEquals(formatted, NewRoomBooking.formatPhone(phone), phone)
        }
        for (phone in listOf("", "123", "+7900123456", "+790012345678", "+19001234567", "+7 900 123-45-6x")) {
            assertNull(NewRoomBooking.formatPhone(phone), phone)
        }
    }

    @Test
    fun cancelDeletesTheBookingById() = runTest {
        assertEquals(CancelBookingResult.Cancelled, mockExchange("/api/booking/bookings/9701", fixture("booking/cancel.json"), method = HttpMethod.Delete) {
            BookingApiImpl(it).cancelBooking(9701)
        })
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/booking/bookings/9701", fixture("booking/error.json"), method = HttpMethod.Delete) {
                BookingApiImpl(it).cancelBooking(9701)
            }
        }
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun cancelReadsAnAlreadyCancelledBookingOnHttp400() = runTest {
        assertEquals(CancelBookingResult.AlreadyCancelled, mockExchange(
            "/api/booking/bookings/9700", fixture("booking/cancel-already.json"), method = HttpMethod.Delete, status = 400,
        ) { BookingApiImpl(it).cancelBooking(9700) })
    }

    @Test
    fun cancelKeepsOtherFailuresAsExceptions() = runTest {
        // The code only counts on HTTP 400; other string codes and statuses stay HTTP failures.
        val cases = listOf(
            fixture("booking/cancel-already.json") to 500,
            fixture("booking/create-server-error.json") to 400,
            fixture("booking/create-too-late.json") to 500,
            "{}" to 400,
        )
        for ((response, status) in cases) {
            val failure = assertFailsWith<MyItmoException.Http> {
                mockExchange("/api/booking/bookings/9700", response, method = HttpMethod.Delete, status = status) {
                    BookingApiImpl(it).cancelBooking(9700)
                }
            }
            assertEquals(status, failure.status)
        }
    }

    @Test
    fun aStringCodeWithObjectDetailsIsAnHttpFailureForOtherCalls() = runTest {
        // Other calls do not read the refusal: the envelope with a string code and object details still decodes
        // to the usual failure, not a decode error.
        val failure = assertFailsWith<MyItmoException.Http> {
            mockExchange("/api/booking/bookings/my", fixture("booking/cancel-already.json"), status = 400) {
                BookingApiImpl(it).getMyBookings()
            }
        }
        assertEquals(400, failure.status)
    }
}
