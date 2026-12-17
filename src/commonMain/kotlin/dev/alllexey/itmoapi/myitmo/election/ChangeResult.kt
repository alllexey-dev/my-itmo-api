package dev.alllexey.itmoapi.myitmo.election

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Answer of the election order writes [ElectionApi.changeSelectedFlows] and [ElectionApi.changeSelectedDisciplines].
 * Observed shapes: `{status, name, flows}` for `order/change` and `{flows}` for `order/`. The shape is not
 * guaranteed, so each field is read on its own: a field that is absent or of another type is null, and a
 * `result` that is null or not an object gives all fields null. The write itself succeeded in every case.
 */
@Serializable
public data class ChangeResult(
    /** Operation status; observed 1 (with a localized "successful choice" name) on `order/change`, other values
     * undocumented. Null when absent or not an integer.
     */
    public val status: Long? = null,
    /** Localized status text; null when absent or not a string. */
    public val name: String? = null,
    /** Flow identifiers after the write, in server order: the selected flows for `order/change`, the flows the
     * server assigned automatically for the new disciplines for `order/`. Null when the answer has no readable
     * flow list (no `result` object, no `flows`, or `flows` is not a list of integers); an empty list means the
     * server reported no flows.
     */
    public val flows: List<Long>? = null,
)

/** Reads a raw order `result` field by field; never throws. */
internal fun readChangeResult(result: JsonElement?): ChangeResult {
    val fields = result as? JsonObject ?: return ChangeResult()
    val flows = (fields["flows"] as? JsonArray)?.map { it.integerOrNull() }
    return ChangeResult(
        status = fields["status"].integerOrNull(),
        name = (fields["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content,
        flows = flows?.takeIf { ids -> ids.all { it != null } }?.filterNotNull(),
    )
}

private fun JsonElement?.integerOrNull(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
