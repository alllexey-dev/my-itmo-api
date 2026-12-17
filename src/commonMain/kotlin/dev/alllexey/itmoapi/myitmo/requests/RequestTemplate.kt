package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive

/** Form definition of a request template from `GET /api/requests/{templateId}`.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class RequestTemplate(
    /** Template name as shown in the catalog and on the form. */
    @SerialName("template_name")
    public val templateName: String = "",
    /** Template description: HTML markup from the server, not plain text. Empty without one. */
    @SerialName("template_description")
    public val templateDescription: String = "",
    /** Files attached to the template (sample forms, instructions). Empty without any. */
    @SerialName("template_files")
    public val templateFiles: List<RequestTemplateFile> = emptyList(),
    /** University units that handle this request. Empty without any. */
    @SerialName("responsible_units")
    public val responsibleUnits: List<RequestResponsibleUnit> = emptyList(),
    /** Wire `unique_flag`; its meaning is not documented by the server. False when absent or null. */
    @SerialName("unique_flag")
    public val uniqueFlag: Boolean = false,
    /** Whether the current user can submit this template now. Observed null; only `false` means
     * the user cannot, and then [userCannotApplyNowReason] usually explains why.
     */
    @SerialName("user_can_apply_now")
    public val userCanApplyNow: Boolean? = null,
    /** Localized reason the user cannot submit now; null when the server gives none. Untrusted wire text. */
    @SerialName("user_cannot_apply_now_reason")
    public val userCannotApplyNowReason: String? = null,
    /** Form fields in display order, including the ones hidden initially. */
    @SerialName("fields_data")
    public val fieldsData: List<RequestField> = emptyList(),
)

/** A file attached to a request template. */
@Serializable
public data class RequestTemplateFile(
    /** File identifier; a number or a string on the wire, kept as its text. */
    @SerialName("file_id")
    @Serializable(with = WireIdTextSerializer::class)
    public val fileId: String = "",
    /** Display file name. */
    @SerialName("file_name")
    public val fileName: String = "",
)

/** A university unit that handles a request template. */
@Serializable
public data class RequestResponsibleUnit(
    /** Unit name. */
    @SerialName("dep_name")
    public val depName: String = "",
    /** Link to the unit's page; empty when absent or null. */
    @SerialName("dep_link")
    public val depLink: String = "",
)

/** One field of a request form.
 * Initial value as the site builds it: [initDictionary] id for a dictionary, otherwise [defaultValue].
 */
@Serializable
public data class RequestField(
    /** Field identifier, unique within the template; used in [RequestsApi.updateRequestForm]. */
    @SerialName("field_id")
    public val fieldId: Long = 0,
    /** Field label. */
    @SerialName("field_name")
    public val fieldName: String = "",
    /** Field kind exactly as the server sends it, for example `dictionary` or `date_time`.
     * Send it back as is; read [kind] to branch on it.
     */
    @SerialName("field_type")
    public val fieldType: String = "",
    /** Whether the field must be filled when it is visible. */
    @SerialName("required_field_flag")
    public val required: Boolean = false,
    /** Read-only field: the user cannot change its prefilled value. */
    @SerialName("disabled_field_flag")
    public val disabled: Boolean = false,
    /** Whether the field is visible before any change; later visibility comes from
     * [RequestsApi.updateRequestForm]. True when absent or null, as on the site.
     */
    @SerialName("show_condition_flag")
    public val shownInitially: Boolean = true,
    /** Dictionary of a `dictionary` field for [RequestsApi.getRequestDictionary]; null for other kinds. */
    @SerialName("dictionary_id")
    public val dictionaryId: Long? = null,
    /** Field whose current value goes as `dep` to the dictionary of a dependent `dictionary` field;
     * null when the field depends on nothing.
     */
    @SerialName("dependent_field_id")
    public val dependentFieldId: Long? = null,
    /** A `dictionary` field that takes several options; they are sent comma-joined. */
    @SerialName("multiple_choice")
    public val multipleChoice: Boolean = false,
    /** Prefilled value of a non-dictionary field as text; empty when absent, null or not a scalar. */
    @SerialName("default_value")
    @Serializable(with = WireScalarTextSerializer::class)
    public val defaultValue: String = "",
    /** Prefilled option of a `dictionary` field; null without one. */
    @SerialName("init_dictionary")
    public val initDictionary: RequestOption? = null,
    /** Hint shown under the field; may contain HTML. Empty without one. */
    @SerialName("field_note")
    public val fieldNote: String = "",
    /** Sub-fields of a `multiple_field` (repeatable blocks), in the order their values go in a block; empty for
     * other kinds. Known only from the site's code, not seen live: see [RequestSubField].
     */
    @SerialName("multiple_field_data")
    public val multipleFieldData: List<RequestSubField> = emptyList(),
    /** Most blocks a `multiple_field` takes; null for no limit. Known only from the site's code, which treats
     * null as no limit. Absence is read as null too, but the site then offers no second block (its check
     * compares with `undefined`); whether the server limits such a field is not known.
     */
    @SerialName("multiple_field_max_block")
    public val multipleFieldMaxBlock: Int? = null,
) {
    /** [fieldType] as a known kind, or [RequestFieldKind.UNKNOWN] for a kind this library does not know. */
    public val kind: RequestFieldKind get() = RequestFieldKind.fromWire(fieldType)
}

/** Field kinds of request forms. Values seen live are listed; anything else is [UNKNOWN]. */
public enum class RequestFieldKind(public val wireValue: String) {
    /** Free text. */
    TEXT("text"),
    /** Number, sent as text. */
    NUMBER("number"),
    /** Date, sent as `DD.MM.YYYY`. */
    DATE("date"),
    /** Date and time, sent as `DD.MM.YYYY HH:mm`. */
    DATE_TIME("date_time"),
    /** Choice from a dictionary ([RequestField.dictionaryId]), single or [RequestField.multipleChoice]. */
    DICTIONARY("dictionary"),
    /** File attachment: upload the file with [RequestsApi.uploadRequestFile], then send its name with
     * [RequestFormValue.file]. Known only from the site's code.
     */
    FILE("file"),
    /** Repeatable blocks of sub-fields ([RequestField.multipleFieldData]), sent with [RequestFormValue.blocks].
     * Known only from the site's code.
     */
    MULTIPLE_FIELD("multiple_field"),
    /** A kind not seen before; [RequestField.fieldType] holds its wire value. */
    UNKNOWN(""),
    ;

    public companion object {
        /** The kind for a wire `field_type`; [UNKNOWN] for anything not listed. */
        public fun fromWire(value: String): RequestFieldKind =
            entries.firstOrNull { it != UNKNOWN && it.wireValue == value } ?: UNKNOWN
    }
}

/** A sub-field of a `multiple_field`: one column of every block. Known only from the site's code (the keys are
 * short camel-case names, unlike the `field_*` keys of [RequestField]); no template with it was read live.
 */
@Serializable
public data class RequestSubField(
    /** Sub-field label. */
    public val name: String = "",
    /** Sub-field kind exactly as the server sends it: `text`, `number`, `date`, `dictionary` or `file` in the
     * site's code; read [kind] to branch on it.
     */
    public val type: String = "",
    /** Whether the sub-field must be filled in every block. The site reads it as a truthy flag; `1`, `"1"` and
     * `"true"` are read as true too.
     */
    @Serializable(with = WireFlagSerializer::class)
    public val required: Boolean = false,
    /** Hint shown under the sub-field; empty without one. Untrusted wire text. */
    public val notice: String = "",
    /** Input size: `S` (any case) makes a narrow input on the site, and a `text` sub-field with any size is one
     * line, without one a multi-line text. Empty without one.
     */
    @Serializable(with = WireScalarTextSerializer::class)
    public val size: String = "",
    /** Dictionary of a `dictionary` sub-field for [RequestsApi.getRequestDictionary]; null for other kinds.
     * The site passes the `multiple_field`'s own [RequestField.fieldId] as `fieldId`.
     */
    public val dictionary: Long? = null,
    /** TOP-LEVEL field ([RequestField.fieldId]) whose current value goes as `dependsOn` to this sub-field's
     * dictionary; null when it depends on nothing. A change of that field clears this column in every block.
     */
    @SerialName("dependsId")
    public val dependsId: Long? = null,
) {
    /** [type] as a known kind, or [RequestSubFieldKind.UNKNOWN]. */
    public val kind: RequestSubFieldKind get() = RequestSubFieldKind.fromWire(type)
}

/** Sub-field kinds of a `multiple_field`, as the site's code renders them; anything else is [UNKNOWN]. */
public enum class RequestSubFieldKind(public val wireValue: String) {
    /** Free text, sent as typed. */
    TEXT("text"),
    /** Number, a plain text input on the site, sent as typed. */
    NUMBER("number"),
    /** Date, sent as `DD.MM.YYYY` ([RequestFormValue.dateText]). */
    DATE("date"),
    /** Choice from the dictionary [RequestSubField.dictionary], sent as the option id. */
    DICTIONARY("dictionary"),
    /** File, sent as the name [RequestsApi.uploadRequestFile] returned. */
    FILE("file"),
    /** A kind the site's code does not render (it prints its name); [RequestSubField.type] holds it. */
    UNKNOWN(""),
    ;

    public companion object {
        /** The kind for a wire `type`; [UNKNOWN] for anything not listed. */
        public fun fromWire(value: String): RequestSubFieldKind =
            entries.firstOrNull { it != UNKNOWN && it.wireValue == value } ?: UNKNOWN
    }
}

/** An option of a dictionary field. */
@Serializable
public data class RequestOption(
    /** Option identifier: the value sent for the field. A number or a string on the wire, kept as its text. */
    @Serializable(with = WireIdTextSerializer::class)
    public val id: String = "",
    /** Option label. */
    public val text: String = "",
)

/** Reads an identifier sent as a number or a string as its text; writes it as a string. */
internal object WireIdTextSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("RequestWireIdText", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeString()
        val primitive = element as? JsonPrimitive
        if (primitive == null || primitive.content == "null" && !primitive.isString) {
            throw kotlinx.serialization.SerializationException("Expected an identifier")
        }
        return primitive.content
    }

    override fun serialize(encoder: Encoder, value: String): Unit = encoder.encodeString(value)
}

/** Reads any scalar (string, number, boolean) as its text; null, objects and arrays become "". */
internal object WireScalarTextSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("RequestWireScalarText", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeString()
        val primitive = element as? JsonPrimitive ?: return ""
        return if (!primitive.isString && primitive.content == "null") "" else primitive.content
    }

    override fun serialize(encoder: Encoder, value: String): Unit = encoder.encodeString(value)
}

/** Reads a flag sent as a boolean, a number or a string: true for `true`, a non-zero number, `"true"` or a
 * non-zero numeric string; false for anything else, null included. Writes a boolean.
 */
internal object WireFlagSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("RequestWireFlag", PrimitiveKind.BOOLEAN)

    override fun deserialize(decoder: Decoder): Boolean {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeBoolean()
        val text = (element as? JsonPrimitive)?.content ?: return false
        if (text.equals("true", ignoreCase = true)) return true
        return text.toDoubleOrNull()?.let { it != 0.0 } ?: false
    }

    override fun serialize(encoder: Encoder, value: Boolean): Unit = encoder.encodeBoolean(value)
}

/** Like [WireScalarTextSerializer], but null, objects and arrays become null instead of "". */
internal object WireNullableScalarTextSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("RequestWireNullableScalarText", PrimitiveKind.STRING).nullable

    override fun deserialize(decoder: Decoder): String? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeString()
        val primitive = element as? JsonPrimitive ?: return null
        return if (!primitive.isString && primitive.content == "null") null else primitive.content
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}
