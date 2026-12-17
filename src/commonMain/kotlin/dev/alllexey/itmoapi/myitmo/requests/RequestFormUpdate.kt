package dev.alllexey.itmoapi.myitmo.requests

import dev.alllexey.itmoapi.core.ItmoApiJson
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format.char
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** Current value of one form field for [RequestsApi.updateRequestForm] and [RequestsApi.submitRequest].
 * Build it with the companion functions ([text], [date], [dateTime], [options], [file], [blocks], [initial],
 * [empty]) so the value is encoded as the server expects; the constructor takes an already encoded value.
 * The `file` and `multiple_field` encodings are known only from the site's code, not from a live call.
 */
public data class RequestFormValue(
    /** [RequestField.fieldId]. */
    public val fieldId: Long,
    /** [RequestField.fieldType] as the server sent it. */
    public val fieldType: String,
    /** Encoded value: an option id for a dictionary (comma-joined for multiple choice), `DD.MM.YYYY` for
     * a date, `DD.MM.YYYY HH:mm` for a date-time, the uploaded name for a file, a JSON array of blocks for a
     * `multiple_field`, plain text otherwise; "" for an empty field.
     */
    public val value: String,
) {
    public companion object {
        /** The value of a `text` or `number` field, or of a kind this library does not know, as is. */
        public fun text(field: RequestField, text: String): RequestFormValue {
            require(field.kind in TEXT_KINDS) { "Field ${field.fieldId} is not a text field" }
            return RequestFormValue(field.fieldId, field.fieldType, text)
        }

        /** The value of a `date` field, encoded as `DD.MM.YYYY`. */
        public fun date(field: RequestField, date: LocalDate): RequestFormValue {
            require(field.kind == RequestFieldKind.DATE) { "Field ${field.fieldId} is not a date field" }
            return RequestFormValue(field.fieldId, field.fieldType, DATE_FORMAT.format(date))
        }

        /** The value of a `date_time` field, encoded as `DD.MM.YYYY HH:mm`; seconds are dropped. */
        public fun dateTime(field: RequestField, dateTime: LocalDateTime): RequestFormValue {
            require(field.kind == RequestFieldKind.DATE_TIME) { "Field ${field.fieldId} is not a date-time field" }
            return RequestFormValue(field.fieldId, field.fieldType, DATE_TIME_FORMAT.format(dateTime))
        }

        /** The value of a `dictionary` field: the [RequestOption.id]s of the chosen options, comma-joined.
         * More than one option needs [RequestField.multipleChoice]; an empty list is an empty field.
         */
        public fun options(field: RequestField, optionIds: List<String>): RequestFormValue {
            require(field.kind == RequestFieldKind.DICTIONARY) { "Field ${field.fieldId} is not a dictionary field" }
            require(optionIds.size <= 1 || field.multipleChoice) { "Field ${field.fieldId} takes one option" }
            return RequestFormValue(field.fieldId, field.fieldType, optionIds.joinToString(","))
        }

        /** The value of a `dictionary` field with one chosen [option]. */
        public fun option(field: RequestField, option: RequestOption): RequestFormValue =
            options(field, listOf(option.id))

        /** The value of a `file` field: [uploadedName], the name [RequestsApi.uploadRequestFile] returned
         * ([RequestUploadedFile.name]); "" leaves the field empty. One file per field, as on the site.
         * Known only from the site's code.
         */
        public fun file(field: RequestField, uploadedName: String): RequestFormValue {
            require(field.kind == RequestFieldKind.FILE) { "Field ${field.fieldId} is not a file field" }
            return RequestFormValue(field.fieldId, field.fieldType, uploadedName)
        }

        /** The value of a `multiple_field`: [blocks] encoded as the JSON text the site sends, an array of blocks,
         * each an array of sub-values as strings in [RequestField.multipleFieldData] order. Sub-values: `text` and
         * `number` as typed, `date` as `DD.MM.YYYY` ([dateText]), `dictionary` the [RequestOption.id], `file` the
         * name [RequestsApi.uploadRequestFile] returned; "" for an empty one.
         *
         * When [RequestField.multipleFieldData] is known, every block must hold one value per sub-field; the
         * number of blocks must be 1 or more and at most [RequestField.multipleFieldMaxBlock]. The site always
         * sends at least one block, of empty strings for an untouched field ([empty]).
         * Known only from the site's code.
         */
        public fun blocks(field: RequestField, blocks: List<List<String>>): RequestFormValue {
            require(field.kind == RequestFieldKind.MULTIPLE_FIELD) { "Field ${field.fieldId} is not a multiple field" }
            require(blocks.isNotEmpty()) { "Field ${field.fieldId} needs at least one block" }
            field.multipleFieldMaxBlock?.let { max ->
                require(blocks.size <= max) { "Field ${field.fieldId} takes at most $max blocks" }
            }
            val width = field.multipleFieldData.size
            if (width > 0) {
                require(blocks.all { it.size == width }) { "Every block of field ${field.fieldId} holds $width values" }
            }
            return RequestFormValue(field.fieldId, field.fieldType, ItmoApiJson.encodeToString(BLOCKS, blocks))
        }

        /** [date] as `DD.MM.YYYY`, the format of `date` sub-values in [blocks]. */
        public fun dateText(date: LocalDate): String = DATE_FORMAT.format(date)

        /** The value the form starts with, as the site builds it: [RequestField.initDictionary] id for a
         * dictionary, one block of empty sub-values for a `multiple_field` (as [empty]),
         * [RequestField.defaultValue] otherwise. Works for every kind.
         */
        public fun initial(field: RequestField): RequestFormValue {
            val value = when (field.kind) {
                RequestFieldKind.DICTIONARY -> field.initDictionary?.id.orEmpty()
                RequestFieldKind.MULTIPLE_FIELD -> emptyBlocks(field)
                else -> field.defaultValue
            }
            return RequestFormValue(field.fieldId, field.fieldType, value)
        }

        /** An empty field: "". A `multiple_field` gets what the site sends for an untouched one: one block of
         * "" per sub-field, for example `[["",""]]` (`[[]]` when [RequestField.multipleFieldData] is empty).
         * Works for every kind.
         */
        public fun empty(field: RequestField): RequestFormValue {
            val value = if (field.kind == RequestFieldKind.MULTIPLE_FIELD) emptyBlocks(field) else ""
            return RequestFormValue(field.fieldId, field.fieldType, value)
        }

        private fun emptyBlocks(field: RequestField): String =
            ItmoApiJson.encodeToString(BLOCKS, listOf(List(field.multipleFieldData.size) { "" }))

        private val BLOCKS = ListSerializer(ListSerializer(String.serializer()))

        private val TEXT_KINDS = setOf(RequestFieldKind.TEXT, RequestFieldKind.NUMBER, RequestFieldKind.UNKNOWN)

        private val DATE_FORMAT = LocalDate.Format {
            day()
            char('.')
            monthNumber()
            char('.')
            year()
        }

        private val DATE_TIME_FORMAT = LocalDateTime.Format {
            date(DATE_FORMAT)
            char(' ')
            hour()
            char(':')
            minute()
        }
    }
}

/** Visibility changes from `POST /api/requests/form_update`: field ids that became visible or hidden. */
@Serializable
public data class RequestFormUpdate(
    /** [RequestField.fieldId]s that became visible; numbers or numeric strings on the wire. */
    public val show: List<Long> = emptyList(),
    /** [RequestField.fieldId]s that became hidden; numbers or numeric strings on the wire. */
    public val hide: List<Long> = emptyList(),
)

/** Wire body of `form_update`: every field as `{field_id: "<id>", field_type, value}`, without
 * `field_type` for dictionaries, exactly as the site sends it.
 */
@Serializable
internal data class RequestFormUpdateBody(
    @SerialName("changed_field") val changedField: Long,
    @SerialName("current_values") val currentValues: List<RequestFormWireValue>,
)

@Serializable
internal data class RequestFormWireValue(
    @SerialName("field_id") val fieldId: String,
    @SerialName("field_type") val fieldType: String? = null,
    val value: String,
)
