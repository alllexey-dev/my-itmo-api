package dev.alllexey.itmoapi.myitmo.booking

import dev.alllexey.itmoapi.core.WireInstantSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Result of [BookingApi.getMyBookings]: bookings the user created or was added to as a co-booker.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class MyRoomBookings(
    /** Count the server reports next to the list. */
    public val count: Int = 0,
    /** Bookings in server order; empty without any (a null list included). */
    @SerialName("list")
    public val bookings: List<RoomBooking> = emptyList(),
)

/** A booking the user created or co-books, from [BookingApi.getMyBookings].
 * Holds personal data (the owner's name and phone, co-bookers) and room passwords: never log it; [toString] keeps
 * only the identifiers, room, times and status. The owner is [ownerIsu]; only the owner may cancel.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class RoomBooking(
    /** Booking identifier; pass it to [BookingApi.cancelBooking]. */
    @SerialName("booking_id")
    public val bookingId: Long = 0,
    /** Start, an offset date-time exposed as an instant; display it in Moscow time. */
    @SerialName("start_datetime")
    @Serializable(with = WireInstantSerializer::class)
    public val start: Instant = Instant.fromEpochMilliseconds(0),
    /** End, an offset date-time exposed as an instant. */
    @SerialName("end_datetime")
    @Serializable(with = WireInstantSerializer::class)
    public val end: Instant = Instant.fromEpochMilliseconds(0),
    /** Event name. */
    public val name: String = "",
    /** Number of participants. */
    public val participants: Int = 0,
    /** ISU number of the owner; differs from the user's own when the user is a co-booker. */
    @SerialName("owner_isu")
    public val ownerIsu: Long = 0,
    /** Full name of the owner. */
    @SerialName("owner_fio")
    public val ownerFio: String = "",
    /** Contact phone given in the booking, as it was sent (the server does not check its format). */
    @SerialName("contact_phone")
    public val contactPhone: String = "",
    /** Comment of the booking; null when none, also when the booking was sent with an empty comment. */
    @SerialName("additional_info")
    public val additionalInfo: String? = null,
    /** The booked room. */
    public val room: BookedRoom = BookedRoom(),
    /** Booked equipment; empty when none. */
    public val equipment: List<BookingEquipment> = emptyList(),
    /** Co-bookers with their ISU numbers and names, personal data; empty when none. The POST sends ISU numbers
     * only ([NewRoomBooking.coBookers]); the server adds the names.
     */
    @SerialName("co_bookers")
    public val coBookers: List<BookingCoBooker> = emptyList(),
    /** Status of the booking, see [BookingStatus]. */
    public val status: BookingStatus = BookingStatus(),
    /** Category of the booked room: only [BookingRoomCategory.categoryId] and [BookingRoomCategory.categoryName]. */
    public val category: BookingRoomCategory = BookingRoomCategory(),
    /** Building identifier. */
    @SerialName("building_id")
    public val buildingId: Long = 0,
    /** Link to a virtual room; observed null. */
    @SerialName("link_to_virtual_room")
    public val linkToVirtualRoom: String? = null,
    /** Invitation link to a virtual room; observed null. */
    @SerialName("link_for_invite_to_virtual_room")
    public val linkForInviteToVirtualRoom: String? = null,
    /** Password of a virtual room, a secret; observed null. */
    @SerialName("password_for_virtual_room")
    public val passwordForVirtualRoom: String? = null,
    /** Password of the room, a secret; observed null. */
    @SerialName("password_for_room")
    public val passwordForRoom: String? = null,
) {
    // TODO: created_at is a string whose format has not been checked.
    // val createdAt: ?
    // TODO: invite and event were only null.
    // val invite: ?
    // val event: ?
    // The answer has no tech_support key: the POST's tech_support cannot be read back.

    override fun toString(): String =
        "RoomBooking(bookingId=$bookingId, roomId=${room.roomId}, start=$start, end=$end, status=$status, details=[redacted])"
}

/** A co-booker of a [RoomBooking], `{isu, fio}`. Personal data: never log it; [toString] leaves it out.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class BookingCoBooker(
    /** ISU number of the co-booker. */
    public val isu: Long = 0,
    /** Full name of the co-booker. */
    public val fio: String = "",
) {
    override fun toString(): String = "BookingCoBooker([redacted])"
}

/** The room of a [RoomBooking]. Non-null defaults are client fallbacks, not evidence of wire optionality. */
@Serializable
public data class BookedRoom(
    /** Room identifier, the same as [BookingRoom.roomId]. */
    @SerialName("room_id")
    public val roomId: Long = 0,
    /** Room name. */
    @SerialName("room_name")
    public val roomName: String = "",
    /** Room number as a string. */
    @SerialName("room_number")
    public val roomNumber: String = "",
    /** Postal address of the building, a single line. */
    public val address: String = "",
    /** Room-level booking horizon in days from today; observed null in this answer, see [BookingRoom.minBookingDays]. */
    @SerialName("min_booking_days")
    public val minBookingDays: Int? = null,
    /** Room-level booking horizon in days from today; observed null in this answer, see [BookingRoom.maxBookingDays]. */
    @SerialName("max_booking_days")
    public val maxBookingDays: Int? = null,
)

/** Contact data the booking service keeps for the user, from [BookingApi.getUserStatus].
 * The phone is personal data: never log it; [toString] leaves it out.
 */
@Serializable
public data class BookingUserStatus(
    /** Phone to prefill the booking form, as stored; null when none is stored. Observed as `+7XXXXXXXXXX` (12
     * characters, no spaces or brackets); the site turns it into the `+7 (XXX) XXX-XX-XX` of
     * [NewRoomBooking.contactPhone], as [NewRoomBooking.formatPhone] does.
     */
    @SerialName("phone_number")
    public val phoneNumber: String? = null,
) {
    override fun toString(): String = "BookingUserStatus(phoneNumber=[redacted])"
}
