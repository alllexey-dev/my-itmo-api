package dev.alllexey.itmoapi.blocking

import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.myitmo.booking.*
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.toKotlinLocalDate

/** Blocking view of [BookingApi] for Java: each method waits for the result on the calling thread.
 * Dates are `java.time.LocalDate`; [NewRoomBooking] keeps `kotlinx.datetime.LocalDateTime` (convert with
 * `kotlinx.datetime.ConvertersKt.toKotlinLocalDateTime`). Do not call from an Android main thread.
 * Mirrors the interface method by method; `BlockingParityTest` fails when the two drift apart.
 */
public class BlockingBooking internal constructor(private val api: BookingApi) {
    /** Blocking [BookingApi.getRoomGroups]. */
    @Throws(MyItmoException::class)
    public fun getRoomGroups(): List<BookingRoomGroup> = runBlocking { api.getRoomGroups() }

    /** Blocking [BookingApi.getRoomCategories]. */
    @Throws(MyItmoException::class)
    public fun getRoomCategories(groupId: Long): List<BookingRoomCategory> = runBlocking { api.getRoomCategories(groupId) }

    /** Blocking [BookingApi.getRoomsInCategory]. */
    @Throws(MyItmoException::class)
    public fun getRoomsInCategory(categoryId: Long): List<BookingRoom> = runBlocking { api.getRoomsInCategory(categoryId) }

    /** Blocking [BookingApi.getRoomBookings]: other people's names and ISU numbers, see there. */
    @Throws(MyItmoException::class)
    public fun getRoomBookings(categoryId: Long, date: LocalDate, statuses: List<Int>): List<RoomOccupancy> =
        runBlocking { api.getRoomBookings(categoryId, date.toKotlinLocalDate(), statuses) }

    /** Blocking [BookingApi.searchRooms]. */
    @Throws(MyItmoException::class)
    public fun searchRooms(search: String): List<BookingRoom> = runBlocking { api.searchRooms(search) }

    /** Blocking [BookingApi.getUserStatus]. */
    @Throws(MyItmoException::class)
    public fun getUserStatus(): BookingUserStatus? = runBlocking { api.getUserStatus() }

    /** Blocking [BookingApi.getMyBookings]. */
    @Throws(MyItmoException::class)
    public fun getMyBookings(): MyRoomBookings = runBlocking { api.getMyBookings() }

    /** Blocking [BookingApi.getBookingStatuses]. */
    @Throws(MyItmoException::class)
    public fun getBookingStatuses(): List<BookingStatus> = runBlocking { api.getBookingStatuses() }

    /** Blocking [BookingApi.getPopularEventNames]. */
    @Throws(MyItmoException::class)
    public fun getPopularEventNames(count: Int): List<String> = runBlocking { api.getPopularEventNames(count) }

    /** Blocking [BookingApi.createBooking]: validate the booking first, the server checks only the start date. */
    @Throws(MyItmoException::class)
    public fun createBooking(booking: NewRoomBooking): CreateBookingResult = runBlocking { api.createBooking(booking) }

    /** Blocking [BookingApi.updateBooking]; known only from the site's code, see there. */
    @Throws(MyItmoException::class)
    public fun updateBooking(bookingId: Long, booking: NewRoomBooking): Unit = runBlocking { api.updateBooking(bookingId, booking) }

    /** Blocking [BookingApi.cancelBooking]. */
    @Throws(MyItmoException::class)
    public fun cancelBooking(bookingId: Long): CancelBookingResult = runBlocking { api.cancelBooking(bookingId) }
}
