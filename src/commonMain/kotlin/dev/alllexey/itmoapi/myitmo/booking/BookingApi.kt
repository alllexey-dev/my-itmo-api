package dev.alllexey.itmoapi.myitmo.booking

import dev.alllexey.itmoapi.core.ItmoTransport
import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.core.toQueryValue
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.builtins.ListSerializer

/** MyITMO room booking: rooms, their occupancy, the user's bookings, booking and cancelling.
 *
 * Reading order: [getRoomGroups] -> [getRoomCategories] (the booking horizon) -> [getRoomsInCategory]
 * (capacity, equipment) -> [getRoomBookings] (occupancy on a date). [searchRooms] finds a room by name or number.
 *
 * The library checks none of the booking rules; the app does, see [NewRoomBooking]. Who may cancel: only the owner
 * ([RoomBooking.ownerIsu]), in statuses 1, 2, 4, 5, 6, before the start. The read calls, [getRoomsInCategory] in
 * particular, sometimes answer HTTP 500 ([MyItmoException.Http]) and succeed on a retry; retry only reads, never
 * [createBooking] or [cancelBooking]. Changing a booking (PATCH), co-bookers and equipment are not supported.
 */
public interface BookingApi {
    /** GET /api/booking/dictionary/rooms/groups; room groups such as coworkings and meeting rooms, classrooms, halls. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomGroups(): List<BookingRoomGroup>

    /** GET /api/booking/dictionary/rooms/categories; categories (usually buildings) of the group [groupId] with
     * the booking horizon in [BookingRoomCategory.minDays] and [BookingRoomCategory.maxDays].
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomCategories(groupId: Long): List<BookingRoomCategory>

    /** GET /api/booking/rooms/roomsInCategory; rooms of the category [categoryId] with capacity, floor, address,
     * equipment and photos. Sometimes answers HTTP 500 ([MyItmoException.Http]); a retry usually succeeds.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomsInCategory(categoryId: Long): List<BookingRoom>

    /** GET /api/booking/rooms/roomBookings; bookings of every room of the category [categoryId] on [date]
     * (sent as ISO yyyy-MM-dd), limited to [statuses], each sent as a repeated `status`. The site sends
     * 1, 2, 5, 6, 8 (the statuses that occupy a room), the my.itmo app 1, 2, 6, 8. An empty list sends no
     * `status`; what the server returns then has not been checked.
     *
     * The result holds other people's bookings with their names and ISU numbers ([OccupiedSlot.ownerFio],
     * [OccupiedSlot.ownerIsu]): third-party personal data that the library returns as the API does. Keep only the
     * busy time and never log, store or forward the names.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomBookings(categoryId: Long, date: LocalDate, statuses: List<Int>): List<RoomOccupancy>

    /** GET /api/booking/rooms/byName; bookable rooms whose name or number matches [search], with their group and
     * category (only [BookingRoom.roomId], [BookingRoom.roomName], [BookingRoom.group] and [BookingRoom.category]).
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun searchRooms(search: String): List<BookingRoom>

    /** GET /api/booking/users/status; the phone the booking service keeps for the user, to prefill the form.
     * Null when the server answers success with a null result.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getUserStatus(): BookingUserStatus?

    /** GET /api/booking/bookings/my; bookings the user created or co-books, of every status. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getMyBookings(): MyRoomBookings

    /** GET /api/booking/bookings/statuses; the status dictionary, see [BookingStatus]. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getBookingStatuses(): List<BookingStatus>

    /** POST /api/booking/bookings/; books a room. The body is an array with exactly this one booking; co-bookers and
     * equipment are sent empty. The booking rules are not checked here, see [NewRoomBooking].
     *
     * The server answers without the new booking's id: find it with [CreatedRoomBooking.findIn] over
     * [getMyBookings]. Never retry a failed call blindly: the booking may have been created; look in
     * [getMyBookings] first.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun createBooking(booking: NewRoomBooking): CreatedRoomBooking

    /** DELETE /api/booking/bookings/{bookingId}; cancels the booking, which then gets status 7 (cancelled).
     * Only the owner may cancel, in statuses 1, 2, 4, 5, 6 and before the start; the library does not check this.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun cancelBooking(bookingId: Long)
}

internal class BookingApiImpl(private val transport: ItmoTransport) : BookingApi {
    override suspend fun getRoomGroups(): List<BookingRoomGroup> = transport.result(
        ListSerializer(BookingRoomGroup.serializer()), HttpMethod.Get, "api/booking/dictionary/rooms/groups",
    )

    override suspend fun getRoomCategories(groupId: Long): List<BookingRoomCategory> = transport.result(
        ListSerializer(BookingRoomCategory.serializer()), HttpMethod.Get, "api/booking/dictionary/rooms/categories",
    ) {
        parameter("groupId", groupId)
    }

    override suspend fun getRoomsInCategory(categoryId: Long): List<BookingRoom> = transport.result(
        ListSerializer(BookingRoom.serializer()), HttpMethod.Get, "api/booking/rooms/roomsInCategory",
    ) {
        parameter("categoryId", categoryId)
    }

    override suspend fun getRoomBookings(categoryId: Long, date: LocalDate, statuses: List<Int>): List<RoomOccupancy> = transport.result(
        ListSerializer(RoomOccupancy.serializer()), HttpMethod.Get, "api/booking/rooms/roomBookings",
    ) {
        parameter("categoryId", categoryId)
        parameter("date", date.toQueryValue())
        statuses.forEach { parameter("status", it) }
    }

    override suspend fun searchRooms(search: String): List<BookingRoom> = transport.result(
        ListSerializer(BookingRoom.serializer()), HttpMethod.Get, "api/booking/rooms/byName",
    ) {
        parameter("search", search)
    }

    override suspend fun getUserStatus(): BookingUserStatus? = transport.resultOrNull(
        BookingUserStatus.serializer(), HttpMethod.Get, "api/booking/users/status",
    )

    override suspend fun getMyBookings(): MyRoomBookings = transport.result(
        MyRoomBookings.serializer(), HttpMethod.Get, "api/booking/bookings/my",
    )

    override suspend fun getBookingStatuses(): List<BookingStatus> = transport.result(
        ListSerializer(BookingStatus.serializer()), HttpMethod.Get, "api/booking/bookings/statuses",
    )

    override suspend fun createBooking(booking: NewRoomBooking): CreatedRoomBooking {
        val sent = booking.copy(start = booking.start.toMinute(), end = booking.end.toMinute())
        transport.send(HttpMethod.Post, "api/booking/bookings/") {
            contentType(ContentType.Application.Json)
            setBody(sent.toWireBody().toString())
        }
        return CreatedRoomBooking(sent.roomId, sent.start, sent.end)
    }

    override suspend fun cancelBooking(bookingId: Long) {
        transport.send(HttpMethod.Delete, "api/booking/bookings/$bookingId")
    }
}
