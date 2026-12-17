package dev.alllexey.itmoapi.myitmo.finances

import dev.alllexey.itmoapi.core.ItmoApiJson
import dev.alllexey.itmoapi.core.MOSCOW
import dev.alllexey.itmoapi.core.WireInstantSerializer
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Reads a scholarship date: an offset date-time as its Moscow calendar date, a date-time without an offset or
 * a bare ISO date as its own date. Returns null for anything else.
 */
internal fun parseScholarshipDate(text: String): LocalDate? {
    val value = text.trim()
    try {
        return ItmoApiJson.decodeFromJsonElement(WireInstantSerializer, JsonPrimitive(value)).toLocalDateTime(MOSCOW).date
    } catch (_: SerializationException) {
    } catch (_: IllegalArgumentException) {
    }
    if (value.length != 10 && (value.length < 11 || value[10] != 'T' && value[10] != ' ')) return null
    return try {
        LocalDate.Formats.ISO.parse(value.take(10))
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** A required scholarship date, see [parseScholarshipDate]; an unrecognizable value fails decoding. Writes ISO. */
internal object ScholarshipDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ScholarshipDate", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDate {
        val text = decoder.decodeString()
        return parseScholarshipDate(text) ?: throw SerializationException("Unrecognized scholarship date")
    }

    override fun serialize(encoder: Encoder, value: LocalDate): Unit = encoder.encodeString(value.toString())
}

/** An optional scholarship date, see [parseScholarshipDate]: null, non-strings and unrecognizable text become
 * null instead of failing. Writes ISO.
 */
internal object LenientScholarshipDateSerializer : KSerializer<LocalDate?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LenientScholarshipDate", PrimitiveKind.STRING).nullable

    override fun deserialize(decoder: Decoder): LocalDate? {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return parseScholarshipDate(decoder.decodeString())
        val primitive = element as? JsonPrimitive ?: return null
        return if (primitive.isString) parseScholarshipDate(primitive.content) else null
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: LocalDate?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value.toString())
    }
}

/** Reads an array tolerantly: object entries that decode as [element] are kept, any other entry is skipped,
 * and a value that is not an array is an empty list.
 */
internal open class TolerantObjectListSerializer<T>(private val element: KSerializer<T>) : KSerializer<List<T>> {
    private val list = ListSerializer(element)
    override val descriptor: SerialDescriptor = list.descriptor

    override fun deserialize(decoder: Decoder): List<T> {
        val tree = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return list.deserialize(decoder)
        val array = tree as? JsonArray ?: return emptyList()
        return array.mapNotNull { entry ->
            if (entry !is JsonObject) return@mapNotNull null
            try {
                ItmoApiJson.decodeFromJsonElement(element, entry)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<T>): Unit = list.serialize(encoder, value)
}

/** `payment_items` of a [ScholarshipAssignment], read tolerantly. */
internal object ScholarshipAssignmentPeriodListSerializer :
    TolerantObjectListSerializer<ScholarshipAssignmentPeriod>(ScholarshipAssignmentPeriod.serializer())

/** The `result` of GET /api/finances/scholarship/account, read tolerantly. */
internal object ScholarshipAssignmentListSerializer :
    TolerantObjectListSerializer<ScholarshipAssignment>(ScholarshipAssignment.serializer())
