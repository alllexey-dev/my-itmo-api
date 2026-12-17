package dev.alllexey.itmoapi.myitmo.finances

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An assigned scholarship from GET /api/finances/scholarship/account.
 * The shape is known only from the my.itmo site's code: it reads `sum` and `payment_items[]` with `date_start`
 * and `date_end`. The only live answer seen was an empty list, so every field is optional: a missing or
 * unreadable value is null or empty, and unknown keys are ignored.
 * Amounts are personal financial data: never log them.
 */
@Serializable
public data class ScholarshipAssignment(
    /** Assigned amount in rubles, possibly with kopecks as a fraction; presumably per month (not verified).
     * Null when absent.
     */
    public val sum: Double? = null,
    /** Periods the scholarship is paid for, in server order; entries that are not objects are skipped. */
    @SerialName("payment_items")
    @Serializable(with = ScholarshipAssignmentPeriodListSerializer::class)
    public val paymentItems: List<ScholarshipAssignmentPeriod> = emptyList(),
)

/** One payment period of a [ScholarshipAssignment]; both bounds are presumably inclusive (not verified).
 * Other keys of the site's `payment_items` entries are not modelled.
 */
@Serializable
public data class ScholarshipAssignmentPeriod(
    /** First day of the period; null when absent or not a recognizable date. Read like
     * [ScholarshipPayout.paymentDate]: a bare date, a date-time without an offset, or an offset date-time in Moscow.
     */
    @SerialName("date_start")
    @Serializable(with = LenientScholarshipDateSerializer::class)
    public val dateStart: LocalDate? = null,
    /** Last day of the period; null when absent, open-ended or not a recognizable date. */
    @SerialName("date_end")
    @Serializable(with = LenientScholarshipDateSerializer::class)
    public val dateEnd: LocalDate? = null,
)
