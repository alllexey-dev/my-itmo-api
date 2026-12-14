package dev.alllexey.itmoapi.myitmo.booking

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Bookable room (or a single seat of a coworking: seats are rooms in this API).
 * [BookingApi.getRoomsInCategory] fills every field; [BookingApi.searchRooms] only [roomId], [roomName], [group]
 * and [category], the rest keep their defaults. Non-null defaults are client fallbacks, not evidence of wire
 * optionality.
 */
@Serializable
public data class BookingRoom(
    /** Room identifier, the `room_id` of [NewRoomBooking.roomId]; equals the ISU room id. */
    @SerialName("room_id")
    public val roomId: Long = 0,
    /** Room name, such as a coworking name or a seat label. */
    @SerialName("room_name")
    public val roomName: String = "",
    /** Room number as a string, usually digits. */
    @SerialName("room_number")
    public val roomNumber: String = "",
    /** Building identifier; null when the server sends none. */
    @SerialName("building_id")
    public val buildingId: Long? = null,
    /** Postal address of the building, a single line. */
    public val address: String = "",
    /** Floor as a string, usually digits. */
    public val floor: String = "",
    /** Area as free text; observed both digits and other text, the unit is not stated. */
    public val area: String = "",
    /** Least number of participants; null when the room sets no lower bound. */
    @SerialName("min_cap")
    public val minCapacity: Int? = null,
    /** Greatest number of participants; null when the room sets no upper bound. */
    @SerialName("max_cap")
    public val maxCapacity: Int? = null,
    /** Room-level booking horizon in days from today; observed alongside the category's, null for no bound. */
    @SerialName("min_booking_days")
    public val minBookingDays: Int? = null,
    /** Room-level booking horizon in days from today; observed null. */
    @SerialName("max_booking_days")
    public val maxBookingDays: Int? = null,
    /** Equipment of the room; empty when there is none (a null list included). */
    public val equipment: List<BookingEquipment> = emptyList(),
    /** Link to a photo of the room as the server sends it; empty without a photo. */
    @SerialName("photo_link")
    public val photoLink: String = "",
    /** Link to a small photo of the room as the server sends it; empty without a photo. */
    @SerialName("photo_link_small")
    public val photoLinkSmall: String = "",
    /** Category of the room; null when absent. */
    public val category: BookingRoomCategory? = null,
    /** Group of the room; null when absent. */
    public val group: BookingRoomGroup? = null,
)

/** One kind of equipment in a room, such as a projector. */
@Serializable
public data class BookingEquipment(
    /** Equipment identifier. */
    @SerialName("equipment_id")
    public val equipmentId: Long = 0,
    /** Equipment name. */
    @SerialName("equipment_name")
    public val equipmentName: String = "",
    /** Number of items of this kind in the room. */
    public val count: Int = 0,
)
