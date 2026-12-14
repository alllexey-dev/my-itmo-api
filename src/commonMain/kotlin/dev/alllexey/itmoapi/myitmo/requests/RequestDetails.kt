package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A submitted request of the current user from `GET /api/requests/my/{requestId}`.
 * Status texts are not mapped to [RequestSummary.status] numbers: there is no status dictionary.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class RequestDetails(
    /** Request identifier, the same as [RequestSummary.id]. */
    @SerialName("request_id")
    public val requestId: Long = 0,
    /** Request name. */
    @SerialName("request_name")
    public val requestName: String = "",
    /** Localized state text from the server; empty when absent or null. */
    @SerialName("request_state")
    public val requestState: String = "",
    /** Localized status text from the server; empty when absent or null. */
    @SerialName("request_status")
    public val requestStatus: String = "",
    /** Machine status tag. Observed `processed` and `rejected` (final: such a request cannot be
     * cancelled) and other values for requests in progress; empty when absent or null.
     */
    @SerialName("request_status_tag")
    public val requestStatusTag: String = "",
    /** Creation date as the server sends it; the format is not verified, so it is not parsed. */
    @SerialName("request_create_date")
    public val requestCreateDate: String = "",
    /** Values entered in the form when the request was submitted. */
    @SerialName("entered_fields")
    public val enteredFields: List<RequestEnteredField> = emptyList(),
    /** Files the office prepared for printing. How to download them is not known; see `spec/services/requests.md`. */
    @SerialName("print_files")
    public val printFiles: List<RequestPrintFile> = emptyList(),
)

/** A value of a submitted request's field. */
@Serializable
public data class RequestEnteredField(
    /** Field identifier of the template. */
    @SerialName("field_id")
    public val fieldId: Long = 0,
    /** Field label. */
    public val name: String = "",
    /** Field kind as the server sends it, see [RequestFieldKind]. */
    public val type: String = "",
    /** Entered value as display text; empty when absent or null. For a `file` field it identifies the uploaded file. */
    public val data: String = "",
) {
    /** [type] as a known kind, or [RequestFieldKind.UNKNOWN]. */
    public val kind: RequestFieldKind get() = RequestFieldKind.fromWire(type)
}

/** A file the office attached to a request for printing. */
@Serializable
public data class RequestPrintFile(
    /** Display file name. */
    @SerialName("print_file_name")
    public val printFileName: String = "",
    /** Server path of the file. The site does not use it as a link and no download endpoint is known. */
    @SerialName("print_file_path")
    public val printFilePath: String = "",
)
