package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.Serializable

/** A category of the v2 request forms from `GET /api/requests/v2/forms` ([RequestsApi.getRequestFormsV2]).
 * The shape was read live once (2026-10-05); the site merges these categories into the catalog of
 * [RequestsApi.getRequestCatalog] by [name]. Non-null defaults are client fallbacks, not evidence of wire optionality.
 */
@Serializable
public data class RequestV2Category(
    /** Category identifier; a number live. */
    public val id: Long = 0,
    /** Category code. */
    public val code: String = "",
    /** Category name; the site shows a nameless category as "other". */
    public val name: String = "",
    /** Icon name of the site's icon set. */
    public val icon: String = "",
    /** Color name of the site's palette. */
    public val color: String = "",
    /** Sort position on the site, ascending; null when absent (the site puts such categories last). */
    public val sortOrder: Int? = null,
    /** Forms of this category. */
    public val forms: List<RequestV2Form> = emptyList(),
)

/** A v2 request form in [RequestV2Category.forms]. A v2 form is a SurveyJS schema filed through its own
 * endpoints; this library lists v2 forms but does not read their schema (`schemaJson`) or file them. Open one on
 * the site instead: `https://my.itmo.ru/requests/new/{alias}`, the link the site's catalog uses.
 */
@Serializable
public data class RequestV2Form(
    /** Form identifier as its text; a number live. The site's code also looks a `p...` route parameter up as
     * an id, but the specification read live gives `p100` as an alias.
     */
    @Serializable(with = WireIdTextSerializer::class)
    public val id: String = "",
    /** Form name. */
    public val name: String = "",
    /** Short description the site shows under the name; plain text. Empty without one. */
    public val description: String = "",
    /** Version of the form's data. */
    public val version: Int = 0,
    /** Form alias, for example `p100`: the path segment of the form's page on the site and the key of the
     * v2 form and submit endpoints.
     */
    public val alias: String = "",
    // Not kept: `schemaJson`, the SurveyJS schema the site's code reads when the catalog carries it (a JSON
    // string in GET /api/requests/v2/forms/{alias}); not seen in the catalog live.
)
