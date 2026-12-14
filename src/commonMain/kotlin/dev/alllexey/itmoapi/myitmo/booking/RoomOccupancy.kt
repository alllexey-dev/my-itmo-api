package dev.alllexey.itmoapi.myitmo.booking

import dev.alllexey.itmoapi.core.WireInstantSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Bookings of one room on the requested date, from [BookingApi.getRoomBookings].
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class RoomOccupancy(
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
    /** Bookings of the room in the requested statuses; empty when the room is free all day. */
    public val bookings: List<OccupiedSlot> = emptyList(),
)

/** A booking that occupies a room, usually someone else's.
 * [ownerIsu] and [ownerFio] are third-party personal data: keep only the busy time unless the app really needs
 * more, and never log, store or forward them. [toString] leaves them out.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class OccupiedSlot(
    /** Booking identifier. */
    @SerialName("booking_id")
    public val bookingId: Long = 0,
    /** Event name given by the owner; free text written by another person. */
    @SerialName("booking_name")
    public val bookingName: String = "",
    /** Start, an offset date-time exposed as an instant; display it in Moscow time. */
    @SerialName("start_datetime")
    @Serializable(with = WireInstantSerializer::class)
    public val start: Instant = Instant.fromEpochMilliseconds(0),
    /** End, an offset date-time exposed as an instant; may fall on another date than the requested one. */
    @SerialName("end_datetime")
    @Serializable(with = WireInstantSerializer::class)
    public val end: Instant = Instant.fromEpochMilliseconds(0),
    /** ISU number of the owner: third-party personal data. Compare it with the user's own to find their bookings. */
    @SerialName("owner_isu")
    public val ownerIsu: Long? = null,
    /** Full name of the owner: third-party personal data. */
    @SerialName("owner_fio")
    public val ownerFio: String? = null,
    /** Status of the booking; null when absent. */
    public val status: BookingStatus? = null,
) {
    override fun toString(): String = "OccupiedSlot(bookingId=$bookingId, start=$start, end=$end, status=$status, owner=[redacted])"
}
