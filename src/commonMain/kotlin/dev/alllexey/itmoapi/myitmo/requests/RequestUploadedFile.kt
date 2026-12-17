package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.Serializable

/** A file stored by `POST /api/requests/upload` ([RequestsApi.uploadRequestFile]): the `result` of the answer.
 * Known only from the site's code, which reads nothing but `result.name`; other keys, if any, are not kept.
 */
@Serializable
public data class RequestUploadedFile(
    /** Server name of the stored file: the value of a `file` field ([RequestFormValue.file]) or of a `file`
     * sub-value of a `multiple_field` block. Its format (a stored name, a uuid, a path) is not known.
     */
    public val name: String = "",
)
