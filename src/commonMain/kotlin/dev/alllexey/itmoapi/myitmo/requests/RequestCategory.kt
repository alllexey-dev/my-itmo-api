package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A category of the request catalog from `GET /api/requests/all`.
 * Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class RequestCategory(
    /** Category identifier. */
    public val id: Long = 0,
    /** Category name. */
    public val name: String = "",
    /** Sort position on the site; observed null. */
    public val order: Int? = null,
    /** Templates of this category. */
    public val requests: List<RequestCatalogTemplate> = emptyList(),
    // Sent by the server, type not verified:
    // val color
    // val icon
)

/** A request template in the catalog; open its form with [RequestsApi.getRequestTemplate]. */
@Serializable
public data class RequestCatalogTemplate(
    /** Template identifier, the `templateId` of [RequestsApi.getRequestTemplate]. */
    public val id: Long = 0,
    /** Template name. */
    public val name: String = "",
    /** Identifier of the category the template belongs to. */
    @SerialName("category_id")
    public val categoryId: Long = 0,
    /** Server template type; observed null, its values are not documented. */
    public val type: String? = null,
)
