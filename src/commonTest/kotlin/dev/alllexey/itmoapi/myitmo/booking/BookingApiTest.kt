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
        assertNull(full.maxBookingDays)
        assertEquals(listOf(BookingEquipment(9501, "Синтетический проектор", 1)), full.equipment)
        assertEquals("https://example.invalid/room.jpg", full.photoLink)
        assertEquals("https://example.invalid/room-small.jpg", full.photoLinkSmall)
        assertEquals(BookingRoomCategory(9201, "Синтетический корпус", 0, 14), full.category)
        assertEquals(BookingRoomGroup(9101, "Синтетические коворкинги", true), full.group)

        assertNull(partial.buildingId)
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
        assertEquals("+7 (900) 000-00-00", status?.phoneNumber)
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
        assertEquals(BookedRoom(9301, "Синтетический коворкинг", "0001", "Тестовая ул., 1", 0, null), booking.room)
        assertEquals(BookingStatus(2, "Отправлена"), booking.status)
        assertEquals(BookingRoomCategory(9201, "Синтетический корпус"), booking.category)
        assertEquals(9401, booking.buildingId)
        assertNull(booking.passwordForRoom)
        assertNull(booking.linkToVirtualRoom)
        val text = booking.toString()
        assertFalse("Тестова" in text || "900" in text, "Personal data must stay out of toString")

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

    @Test
    fun createPostsAnArrayWithOneBookingInMoscowMinutesAndFindsItInMyBookings() = runTest {
        val body = """[{"name":"Синтетическая бронь","additional_info":"","participants":4,""" +
            """"contact_phone":"+7 (900) 000-00-00","event_id":null,"co_bookers":[],""" +
            """"start_datetime":"2026-09-02 12:00","end_datetime":"2026-09-02 13:00","room_id":9301,""" +
            """"equipment":[],"tech_support":false}]"""
        val booking = NewRoomBooking(
            roomId = 9301,
            name = "Синтетическая бронь",
            participants = 4,
            contactPhone = "+7 (900) 000-00-00",
            start = LocalDateTime(2026, 9, 2, 12, 0, 30),
            end = LocalDateTime(2026, 9, 2, 13, 0),
        )
        assertFalse("900" in booking.toString())
        val created = mockExchange("/api/booking/bookings/", fixture("booking/create.json"), method = HttpMethod.Post, body = body) {
            BookingApiImpl(it).createBooking(booking)
        }
        assertEquals(CreatedRoomBooking(9301, LocalDateTime(2026, 9, 2, 12, 0), LocalDateTime(2026, 9, 2, 13, 0)), created)

        val mine = mockExchange("/api/booking/bookings/my", fixture("booking/my.json")) {
            BookingApiImpl(it).getMyBookings()
        }
        // The fixture also has an earlier cancelled booking of the same slot: the newest one wins.
        assertEquals(9701, created.findIn(mine.bookings)?.bookingId)
        assertNull(created.copy(roomId = 9302).findIn(mine.bookings))
        assertNull(created.copy(start = LocalDateTime(2026, 9, 2, 12, 30)).findIn(mine.bookings))
    }

    @Test
    fun createWithAComment() = runTest {
        val body = """[{"name":"Синтетика","additional_info":"Синтетический комментарий","participants":1,""" +
            """"contact_phone":"+7 (900) 000-00-00","event_id":null,"co_bookers":[],""" +
            """"start_datetime":"2026-09-02 08:00","end_datetime":"2026-09-02 08:30","room_id":9302,""" +
            """"equipment":[],"tech_support":false}]"""
        mockExchange("/api/booking/bookings/", fixture("booking/create.json"), method = HttpMethod.Post, body = body) {
            BookingApiImpl(it).createBooking(
                NewRoomBooking(9302, "Синтетика", 1, "+7 (900) 000-00-00",
                    LocalDateTime(2026, 9, 2, 8, 0), LocalDateTime(2026, 9, 2, 8, 30), "Синтетический комментарий"),
            )
        }
    }

    @Test
    fun createRefusalIsAnApiError() = runTest {
        val body = """[{"name":"Синтетика","additional_info":"","participants":1,""" +
            """"contact_phone":"+7 (900) 000-00-00","event_id":null,"co_bookers":[],""" +
            """"start_datetime":"2026-09-02 08:00","end_datetime":"2026-09-02 09:00","room_id":9301,""" +
            """"equipment":[],"tech_support":false}]"""
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/booking/bookings/", fixture("booking/error.json"), method = HttpMethod.Post, body = body, status = 400) {
                BookingApiImpl(it).createBooking(
                    NewRoomBooking(9301, "Синтетика", 1, "+7 (900) 000-00-00", LocalDateTime(2026, 9, 2, 8, 0), LocalDateTime(2026, 9, 2, 9, 0)),
                )
            }
        }
        assertEquals(400, failure.status)
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun cancelDeletesTheBookingById() = runTest {
        mockExchange("/api/booking/bookings/9701", fixture("booking/cancel.json"), method = HttpMethod.Delete) {
            BookingApiImpl(it).cancelBooking(9701)
        }
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/booking/bookings/9701", fixture("booking/error.json"), method = HttpMethod.Delete) {
                BookingApiImpl(it).cancelBooking(9701)
            }
        }
        assertEquals(100, failure.errorCode)
    }
}
