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
    public val ownerIsu: Long? = null,
    /** Full name of the owner. */
    @SerialName("owner_fio")
    public val ownerFio: String? = null,
    /** Contact phone given in the booking. */
    @SerialName("contact_phone")
    public val contactPhone: String? = null,
    /** Comment of the booking; observed null. */
    @SerialName("additional_info")
    public val additionalInfo: String? = null,
    /** The booked room. */
    public val room: BookedRoom = BookedRoom(),
    /** Booked equipment; empty when none. */
    public val equipment: List<BookingEquipment> = emptyList(),
    /** Status of the booking; null when absent. */
    public val status: BookingStatus? = null,
    /** Category of the booked room; null when absent. */
    public val category: BookingRoomCategory? = null,
    /** Building identifier; null when absent. */
    @SerialName("building_id")
    public val buildingId: Long? = null,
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
    // TODO: co_bookers was only an empty array; the site sends ISU numbers and the my.itmo app {isu, fio} objects.
    // val coBookers: List<?>
    // TODO: created_at is a string whose format has not been checked.
    // val createdAt: ?
    // TODO: invite and event were only null.
    // val invite: ?
    // val event: ?

    override fun toString(): String =
        "RoomBooking(bookingId=$bookingId, roomId=${room.roomId}, start=$start, end=$end, status=$status, details=[redacted])"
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
    /** Room-level booking horizon in days from today; null for no bound. */
    @SerialName("min_booking_days")
    public val minBookingDays: Int? = null,
    /** Room-level booking horizon in days from today; observed null. */
    @SerialName("max_booking_days")
    public val maxBookingDays: Int? = null,
)

/** Contact data the booking service keeps for the user, from [BookingApi.getUserStatus].
 * The phone is personal data: never log it; [toString] leaves it out.
 */
@Serializable
public data class BookingUserStatus(
    /** Phone to prefill the booking form, as stored; null when none is stored. The format is not guaranteed to be
     * the `+7 (XXX) XXX-XX-XX` that [NewRoomBooking.contactPhone] needs.
     */
    @SerialName("phone_number")
    public val phoneNumber: String? = null,
) {
    override fun toString(): String = "BookingUserStatus(phoneNumber=[redacted])"
}
