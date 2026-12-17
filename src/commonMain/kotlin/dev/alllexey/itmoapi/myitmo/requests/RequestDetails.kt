package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A submitted request of the current user from `GET /api/requests/my/{requestId}`.
 * Status texts are not mapped to [RequestSummary.status] numbers: there is no status dictionary. The one pair
 * seen live is status 1 ("Обработана") in the list with the tag `processed` here.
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
    /** Files prepared for printing; download one with [RequestsApi.downloadMyRequest] and [RequestPrintFile.downloadId]. */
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
    /** Entered value as display text; empty when absent or null. For a `file` field, the stored file to pass to
     * [RequestsApi.downloadMyRequestFile] (known only from the site's code); a `file` field was seen live without
     * the `data` key, and then there is nothing to download. A number on the wire is kept as its text.
     */
    @Serializable(with = WireScalarTextSerializer::class)
    public val data: String = "",
    /** Display name of the file of a `file` field; empty when absent or null. Known only from the site's code. */
    @SerialName("file_name")
    public val fileName: String = "",
    /** Blocks of a `multiple_field`; null for other kinds and when absent. Known only from the site's code. */
    @SerialName("multiple_data")
    public val multipleData: RequestEnteredBlocks? = null,
) {
    /** [type] as a known kind, or [RequestFieldKind.UNKNOWN]. */
    public val kind: RequestFieldKind get() = RequestFieldKind.fromWire(type)
}

/** Entered blocks of a `multiple_field` of a submitted request, as the site's request view reads them.
 * Known only from the site's code; never seen live.
 */
@Serializable
public data class RequestEnteredBlocks(
    /** Sub-field columns, in the order of the values in each block. */
    public val headers: List<RequestEnteredBlockHeader> = emptyList(),
    /** Blocks, each a list of display values by [headers] position; null for a sub-field the block does not show
     * (the site skips it). Numbers and booleans are kept as their text; objects and arrays become null.
     */
    public val values: List<List<@Serializable(with = WireNullableScalarTextSerializer::class) String?>> = emptyList(),
)

/** A sub-field column of [RequestEnteredBlocks]. */
@Serializable
public data class RequestEnteredBlockHeader(
    /** Sub-field label. */
    public val name: String = "",
)

/** A file of a request prepared for printing. Every one seen live pointed to the application PDF of its request. */
@Serializable
public data class RequestPrintFile(
    /** Display file name. */
    @SerialName("print_file_name")
    public val printFileName: String = "",
    /** Server path of the file. Every one seen live was the id of the request itself: the file is
     * `GET /api/requests/my/{print_file_path}/download`, see [downloadId]. A number on the wire is kept as its text.
     */
    @SerialName("print_file_path")
    @Serializable(with = WireScalarTextSerializer::class)
    public val printFilePath: String = "",
) {
    /** The id to pass to [RequestsApi.downloadMyRequest] to get this file; null when [printFilePath] is not
     * a number (never seen).
     */
    public val downloadId: Long? get() = printFilePath.toLongOrNull()
}
