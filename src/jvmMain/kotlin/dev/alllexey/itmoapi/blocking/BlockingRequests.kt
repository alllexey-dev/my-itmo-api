package dev.alllexey.itmoapi.blocking

import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.myitmo.requests.*
import kotlinx.coroutines.runBlocking

/** Blocking view of [RequestsApi] for Java: each method waits for the result on the calling thread.
 * Do not call from an Android main thread.
 * Mirrors the interface method by method; `BlockingParityTest` fails when the two drift apart.
 */
public class BlockingRequests internal constructor(private val api: RequestsApi) {
    /** Blocking [RequestsApi.getMyRequests]. */
    @Throws(MyItmoException::class)
    public fun getMyRequests(): List<RequestSummary> = runBlocking { api.getMyRequests() }

    /** Blocking [RequestsApi.getRequestCatalog]. */
    @Throws(MyItmoException::class)
    public fun getRequestCatalog(): List<RequestCategory> = runBlocking { api.getRequestCatalog() }

    /** Blocking [RequestsApi.getRequestTemplate]. */
    @Throws(MyItmoException::class)
    public fun getRequestTemplate(templateId: Long): RequestTemplate = runBlocking { api.getRequestTemplate(templateId) }

    /** Blocking [RequestsApi.getRequestDictionary]. */
    @JvmOverloads
    @Throws(MyItmoException::class)
    public fun getRequestDictionary(
        dictionaryId: Long,
        fieldId: Long? = null,
        query: String? = null,
        dependsOn: String? = null,
    ): List<RequestOption> = runBlocking { api.getRequestDictionary(dictionaryId, fieldId, query, dependsOn) }

    /** Blocking [RequestsApi.updateRequestForm]. */
    @Throws(MyItmoException::class)
    public fun updateRequestForm(changedFieldId: Long, currentValues: List<RequestFormValue>): RequestFormUpdate =
        runBlocking { api.updateRequestForm(changedFieldId, currentValues) }

    /** Blocking [RequestsApi.getMyRequest]. */
    @Throws(MyItmoException::class)
    public fun getMyRequest(requestId: Long): RequestDetails = runBlocking { api.getMyRequest(requestId) }

    /** Blocking [RequestsApi.downloadMyRequest]. */
    @Throws(MyItmoException::class)
    public fun downloadMyRequest(requestId: Long): ByteArray = runBlocking { api.downloadMyRequest(requestId) }

    /** Blocking [RequestsApi.submitRequest]. */
    @Throws(MyItmoException::class)
    public fun submitRequest(templateId: Long, values: List<RequestFormValue>): RequestSubmitResult =
        runBlocking { api.submitRequest(templateId, values) }

    /** Blocking [RequestsApi.uploadRequestFile]; known only from the site's code, see there. */
    @JvmOverloads
    @Throws(MyItmoException::class)
    public fun uploadRequestFile(
        bytes: ByteArray,
        fileName: String,
        contentType: String = "application/octet-stream",
    ): RequestUploadedFile = runBlocking { api.uploadRequestFile(bytes, fileName, contentType) }

    /** Blocking [RequestsApi.downloadRequestTemplateFile]; known only from the site's code, see there. */
    @Throws(MyItmoException::class)
    public fun downloadRequestTemplateFile(fileId: String): ByteArray = runBlocking { api.downloadRequestTemplateFile(fileId) }

    /** Blocking [RequestsApi.downloadMyRequestFile]; known only from the site's code, see there. */
    @Throws(MyItmoException::class)
    public fun downloadMyRequestFile(data: String): ByteArray = runBlocking { api.downloadMyRequestFile(data) }

    /** Blocking [RequestsApi.getRequestFormsV2]. */
    @Throws(MyItmoException::class)
    public fun getRequestFormsV2(): List<RequestV2Category> = runBlocking { api.getRequestFormsV2() }

    /** Blocking [RequestsApi.cancelMyRequest]. */
    @Throws(MyItmoException::class)
    public fun cancelMyRequest(requestId: Long): Unit = runBlocking { api.cancelMyRequest(requestId) }
}
