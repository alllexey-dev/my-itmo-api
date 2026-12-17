package dev.alllexey.itmoapi.myitmo.finances

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One payout date from GET /api/finances/scholarship/income: what was credited to the bank account on that date
 * and which accruals it was made of. Sums and the masked account are personal financial data: never log them.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class ScholarshipPayout(
    /** Payment date. The wire value is a date-time; an offset date-time is read as its Moscow calendar date,
     * a date-time without an offset (or a bare date) as its own date. The time of day carries no meaning here.
     */
    @SerialName("payment_date")
    @Serializable(with = ScholarshipDateSerializer::class)
    public val paymentDate: LocalDate = LocalDate(1970, 1, 1),
    /** What was paid on [paymentDate]. */
    public val payment: ScholarshipPayment = ScholarshipPayment(),
)

/** The `payment` object of a [ScholarshipPayout]. */
@Serializable
public data class ScholarshipPayment(
    /** Amounts credited to the bank account, one entry per payment item. */
    public val income: List<ScholarshipPayoutItem> = emptyList(),
    /** Breakdown of the same payout by accrual kind (scholarship types, allowances and the like). */
    @SerialName("income_details")
    public val incomeDetails: List<ScholarshipPayoutItem> = emptyList(),
)

/** One credited amount or one accrual kind of a [ScholarshipPayment]; both lists share this shape.
 * [toString] hides [maskedAccount].
 */
@Serializable
public data class ScholarshipPayoutItem(
    /** Payment item (accrual kind) identifier. */
    @SerialName("item_id")
    public val itemId: Long = 0,
    /** Payment item name as the site shows it. */
    @SerialName("item_name")
    public val itemName: String = "",
    /** Amount in rubles, possibly with kopecks as a fraction. */
    public val sum: Double = 0.0,
    /** Bank account the amount went to, already masked by the server (wire key `account`); null when the
     * server sends none. Personal financial data: never log it.
     */
    @SerialName("account")
    public val maskedAccount: String? = null,
    /** Free-text comment of the accounting system; null when the server sends none. */
    public val comment: String? = null,
) {
    override fun toString(): String =
        "ScholarshipPayoutItem(itemId=$itemId, itemName=$itemName, sum=$sum, maskedAccount=[redacted], comment=$comment)"
}
