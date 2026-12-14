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
import kotlinx.serialization.builtins.serializer

/** MyITMO room booking: rooms, their occupancy, the user's bookings, booking and cancelling.
 *
 * Reading order: [getRoomGroups] -> [getRoomCategories] (the booking horizon) -> [getRoomsInCategory]
 * (capacity, equipment) -> [getRoomBookings] (occupancy on a date). [searchRooms] finds a room by name or number.
 *
 * Neither the library nor the server checks the booking rules (overlaps included), except the start date; the app
 * must, see [NewRoomBooking]. Who may cancel: only the owner ([RoomBooking.ownerIsu]), in statuses 1, 2, 4, 5, 6, before the
 * start. The read calls, [getRoomsInCategory] in particular, sometimes answer HTTP 500 ([MyItmoException.Http]) and
 * succeed on a retry; retry only reads, never [createBooking], [updateBooking] or [cancelBooking].
 */
public interface BookingApi {
    /** GET /api/booking/dictionary/rooms/groups; room groups such as coworkings and meeting rooms, classrooms, halls. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomGroups(): List<BookingRoomGroup>

    /** GET /api/booking/dictionary/rooms/categories; categories (usually buildings) of the group [groupId] with
     * the booking horizon in [BookingRoomCategory.minDays] and [BookingRoomCategory.maxDays]. This is where the
     * horizon is: the category nested in a [BookingRoom] has it null.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomCategories(groupId: Long): List<BookingRoomCategory>

    /** GET /api/booking/rooms/roomsInCategory; rooms of the category [categoryId] with capacity, floor, address,
     * equipment and photos. Sometimes answers HTTP 500 ([MyItmoException.Http]); a retry usually succeeds.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRoomsInCategory(categoryId: Long): List<BookingRoom>

    /** GET /api/booking/rooms/roomBookings; every room of the category [categoryId], each with its bookings on [date]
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
     * Null when the server answers success with a null result. The phone comes as `+7XXXXXXXXXX`; the form needs
     * [NewRoomBooking.formatPhone] of it.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getUserStatus(): BookingUserStatus?

    /** GET /api/booking/bookings/my; bookings the user created or co-books, of every status. A cancelled booking
     * stays in the list with status 7.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getMyBookings(): MyRoomBookings

    /** GET /api/booking/bookings/statuses; the status dictionary, see [BookingStatus]. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getBookingStatuses(): List<BookingStatus>

    /** GET /api/booking/users/event/mostPopular; up to [count] event names for the hint of the booking form, most
     * frequent first, as the server picks them (the site asks for 5). Empty when there are none.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getPopularEventNames(count: Int): List<String>

    /** POST /api/booking/bookings/; books a room. The body is an array with exactly this one booking.
     *
     * The server accepts nearly anything (checked live on 2026-12-14): an end before the start, more participants
     * than [BookingRoom.maxCapacity], a slot outside 08:00-23:00, a phone such as `123` and a slot that overlaps
     * another booking of the same owner in the same room all created a booking (whether it refuses an overlap with
     * another person's booking was not checked). Validate [booking] before calling, overlaps against
     * [getRoomBookings] included, see [NewRoomBooking]. The one server check is the start date, answered as
     * [CreateBookingResult.TooLate] (the start has passed) or [CreateBookingResult.TooEarly] (beyond the horizon);
     * on success the answer carries the new booking's id, [CreateBookingResult.Created].
     *
     * Any other failure throws, an HTTP 500 that is not the start date refusal included ([MyItmoException.Http]).
     * Never retry a failed call blindly: the booking may have been created; look in [getMyBookings] first.
     * Co-bookers go as ISU numbers, the site's format, which the server accepts (checked live; it accepted the
     * owner as their own co-booker). Equipment and technical support follow the site's code, not checked live.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun createBooking(booking: NewRoomBooking): CreateBookingResult

    /** PATCH /api/booking/bookings/; replaces booking [bookingId] with [booking]. Known only from the site's code,
     * never called live: the request is the site's (an array with one booking carrying `booking_id`, and the event
     * name as both `event_name` and `name`), the answer was never seen, so only the envelope's success is read.
     * The site offers it only to the owner of a booking in status 5 (needs editing); the library does not check
     * this, nor the rules of [NewRoomBooking]. Whether the server refuses a start date the way [createBooking]
     * does is unknown: such a refusal throws.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun updateBooking(bookingId: Long, booking: NewRoomBooking)

    /** DELETE /api/booking/bookings/{bookingId}; cancels the booking, which then gets status 7 (cancelled) and stays
     * in [getMyBookings]: [CancelBookingResult.Cancelled]. A booking cancelled before answers HTTP 400 with
     * `already_cancelled_booking`, returned as [CancelBookingResult.AlreadyCancelled]; any other failure throws.
     * Only the owner may cancel, in statuses 1, 2, 4, 5, 6 and before the start; the library does not check this.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun cancelBooking(bookingId: Long): CancelBookingResult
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

    override suspend fun getPopularEventNames(count: Int): List<String> = transport.result(
        ListSerializer(String.serializer()), HttpMethod.Get, "api/booking/users/event/mostPopular",
    ) {
        parameter("counts", count)
    }

    override suspend fun createBooking(booking: NewRoomBooking): CreateBookingResult = transport.resultOrRefusal(
        ListSerializer(CreatedBookingWire.serializer()),
        HttpMethod.Post,
        "api/booking/bookings/",
        refusal = ::horizonRefusalOf,
        success = { created ->
            val first = created.firstOrNull() ?: throw MyItmoException.Empty()
            CreateBookingResult.Created(first.bookingId, first.statusId)
        },
    ) {
        contentType(ContentType.Application.Json)
        setBody(booking.toWireBody().toString())
    }

    override suspend fun updateBooking(bookingId: Long, booking: NewRoomBooking) {
        transport.send(HttpMethod.Patch, "api/booking/bookings/") {
            contentType(ContentType.Application.Json)
            setBody(booking.toWireUpdateBody(bookingId).toString())
        }
    }

    override suspend fun cancelBooking(bookingId: Long): CancelBookingResult = transport.sendOrRefusal(
        HttpMethod.Delete,
        "api/booking/bookings/$bookingId",
        refusal = ::cancelRefusalOf,
        success = CancelBookingResult.Cancelled,
    )
}
