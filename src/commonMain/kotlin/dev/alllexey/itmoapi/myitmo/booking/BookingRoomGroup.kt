package dev.alllexey.itmoapi.myitmo.booking

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Room group of the booking service, such as coworkings and meeting rooms, the classroom pool or assembly halls.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class BookingRoomGroup(
    /** Group identifier; pass it to [BookingApi.getRoomCategories]. */
    @SerialName("group_id")
    public val groupId: Long = 0,
    /** Group name, localized by `Accept-Language`. */
    @SerialName("group_name")
    public val groupName: String = "",
    /**
     * Whether a time under another person's booking that is not agreed yet (any status but 1) may still be
     * requested: such a booking does not occupy the room, and the staff choose between the requests. Says nothing
     * about approval: a new booking is "sent" (status 2) in a group without the flag too.
     */
    @SerialName("can_book_unconfirmed")
    public val canBookUnconfirmed: Boolean = false,
)

/** Room category of a group, usually a building or a space, with the booking horizon.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class BookingRoomCategory(
    /** Category identifier; pass it to [BookingApi.getRoomsInCategory] and [BookingApi.getRoomBookings]. */
    @SerialName("category_id")
    public val categoryId: Long = 0,
    /** Category name, often a building or a space. */
    @SerialName("category_name")
    public val categoryName: String = "",
    /** Earliest bookable date in days from today (Moscow); null or absent when the category sets no bound.
     * Absent in categories nested in [BookingApi.searchRooms] results, null in those nested in [BookingRoom].
     */
    @SerialName("min_days")
    public val minDays: Int? = null,
    /** Length of the booking horizon in days, an exclusive bound: the bookable dates are today .. today +
     * maxDays - 1 (Moscow). Checked live with 7: today + 6 was accepted, today + 7 refused
     * ([CreateBookingResult.TooEarly]). Null for most categories, and in those nested in [BookingRoom]; what the
     * server allows then is unknown.
     */
    @SerialName("max_days")
    public val maxDays: Int? = null,
)

/** Booking status, an entry of [BookingApi.getBookingStatuses] and the status of a booking.
 * Observed ids: 1 approved, 2 sent, 3 rejected, 4 draft, 5 needs editing, 6 under review, 7 cancelled, 8 done.
 * A new booking is 2, a cancelled one 7. Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class BookingStatus(
    /** Status identifier, see the class description. */
    @SerialName("status_id")
    public val statusId: Int = 0,
    /** Status name, localized by `Accept-Language`. */
    @SerialName("status_name")
    public val statusName: String = "",
)
