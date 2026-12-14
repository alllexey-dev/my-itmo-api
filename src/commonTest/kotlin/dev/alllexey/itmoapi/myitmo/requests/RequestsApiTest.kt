package dev.alllexey.itmoapi.myitmo.requests

import dev.alllexey.itmoapi.core.*
import dev.alllexey.itmoapi.testing.mockExchange
import dev.alllexey.itmoapi.testing.fixture
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

class RequestsApiTest {
    @Test
    fun currentUserRequestsKeepNoticeExtensibleStatusBothInstantsAndTemplate() = runTest {
        val requests = mockExchange("/api/requests/my", fixture("requests/my.json")) {
            RequestsApiImpl(it).getMyRequests()
        }
        assertEquals(RequestSummary(7001, "Synthetic request", "Synthetic notice", 91, "Synthetic status",
            Instant.parse("2026-01-05T06:00:00Z"), Instant.parse("2026-01-06T07:30:00Z"), templateId = 9001), requests[0])
        // A summary without template_id still decodes; the positional constructor is unchanged.
        assertEquals(RequestSummary(7002, "Synthetic older request", "", 3, "Synthetic status",
            Instant.parse("2025-11-02T09:00:00Z"), Instant.parse("2025-11-02T09:00:00Z")), requests[1])
        assertNull(requests[1].templateId)
    }

    @Test
    fun emptyRequestsAndHttp400Api100ArePreserved() = runTest {
        assertTrue(mockExchange("/api/requests/my", fixture("requests/empty.json")) {
            RequestsApiImpl(it).getMyRequests()
        }.isEmpty())
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/requests/my", fixture("requests/error.json"), status = 400) {
                RequestsApiImpl(it).getMyRequests()
            }
        }
        assertEquals(400, failure.status)
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun catalogGroupsTemplatesByCategory() = runTest {
        val catalog = mockExchange("/api/requests/all", fixture("requests/catalog.json")) {
            RequestsApiImpl(it).getRequestCatalog()
        }
        assertEquals(listOf(
            RequestCategory(41, "Synthetic documents", 1, listOf(
                RequestCatalogTemplate(9001, "Synthetic certificate", 41, null),
                RequestCatalogTemplate(9002, "Synthetic statement", 41, "synthetic"),
            )),
            RequestCategory(42, "Synthetic empty category", null, emptyList()),
        ), catalog)
    }

    @Test
    fun templateDecodesEveryFieldKindDefaultsAndUnknownKinds() = runTest {
        val template = mockExchange("/api/requests/9001", fixture("requests/template.json")) {
            RequestsApiImpl(it).getRequestTemplate(9001)
        }
        assertEquals("Synthetic certificate", template.templateName)
        assertEquals("<p>Synthetic description</p>", template.templateDescription)
        assertEquals(listOf(RequestTemplateFile("501", "synthetic-sample.pdf"), RequestTemplateFile("502", "synthetic-guide.pdf")),
            template.templateFiles)
        assertEquals(listOf(RequestResponsibleUnit("Synthetic office", "")), template.responsibleUnits)
        assertEquals(true, template.userCanApplyNow)
        assertNull(template.userCannotApplyNowReason)

        val fields = template.fieldsData.associateBy { it.fieldId }
        assertEquals(
            listOf(
                RequestFieldKind.DICTIONARY, RequestFieldKind.DICTIONARY, RequestFieldKind.NUMBER, RequestFieldKind.TEXT,
                RequestFieldKind.DATE, RequestFieldKind.DATE_TIME, RequestFieldKind.FILE, RequestFieldKind.MULTIPLE_FIELD,
                RequestFieldKind.UNKNOWN,
            ),
            template.fieldsData.map { it.kind },
        )
        assertEquals("synthetic_kind", fields.getValue(19).fieldType)

        val language = fields.getValue(11)
        assertEquals(RequestField(11, "Synthetic language", "dictionary", required = true, disabled = false,
            shownInitially = true, dictionaryId = 301, dependentFieldId = null, multipleChoice = false, defaultValue = "",
            initDictionary = RequestOption("1", "Synthetic option A"), fieldNote = ""), language)
        val place = fields.getValue(12)
        assertFalse(place.shownInitially)
        assertEquals(11, place.dependentFieldId)
        assertTrue(place.multipleChoice)
        assertEquals("Synthetic note", place.fieldNote)
        assertEquals("1", fields.getValue(13).defaultValue)
        assertFalse(fields.getValue(13).multipleChoice)
        assertNull(fields.getValue(13).dictionaryId)
        assertTrue(fields.getValue(14).disabled)
        assertEquals("synthetic-contact", fields.getValue(14).defaultValue)
        // Absent flags take the site's defaults: visible, optional, editable.
        assertTrue(fields.getValue(16).shownInitially)
        assertFalse(fields.getValue(16).required)
        assertEquals("", fields.getValue(17).defaultValue)
    }

    @Test
    fun closedTemplateCarriesTheReasonAndNullListsBecomeEmpty() = runTest {
        val template = mockExchange("/api/requests/9002", fixture("requests/template-closed.json")) {
            RequestsApiImpl(it).getRequestTemplate(9002)
        }
        assertEquals(false, template.userCanApplyNow)
        assertEquals("Synthetic reason", template.userCannotApplyNowReason)
        assertEquals("", template.templateDescription)
        assertTrue(template.templateFiles.isEmpty() && template.responsibleUnits.isEmpty() && template.fieldsData.isEmpty())
        assertFalse(template.uniqueFlag)
    }

    @Test
    fun templateErrorIsApi() = runTest {
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/requests/1", fixture("requests/error.json"), status = 400) {
                RequestsApiImpl(it).getRequestTemplate(1)
            }
        }
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun dictionarySendsFieldQueryAndDependencyAndKeepsIdsAsText() = runTest {
        val options = mockExchange(
            "/api/requests/dict/302",
            fixture("requests/dictionary.json"),
            query = mapOf("field" to listOf("12"), "q" to listOf("syn"), "dep" to listOf("1")),
        ) {
            RequestsApiImpl(it).getRequestDictionary(302, fieldId = 12, query = "syn", dependsOn = "1")
        }
        assertEquals(listOf(RequestOption("21", "Synthetic option B"), RequestOption("22", "Synthetic option C")), options)
    }

    @Test
    fun dictionaryOmitsNullParameters() = runTest {
        val options = mockExchange("/api/requests/dict/301", fixture("requests/empty.json")) {
            RequestsApiImpl(it).getRequestDictionary(301)
        }
        assertTrue(options.isEmpty())
    }

    @Test
    fun formUpdateSendsEveryFieldAsTheSiteDoes() = runTest {
        val update = mockExchange(
            "/api/requests/form_update",
            fixture("requests/form-update.json"),
            method = HttpMethod.Post,
            body = """{"changed_field":11,"current_values":[""" +
                """{"field_id":"11","value":"1"},""" +
                """{"field_id":"13","field_type":"number","value":"1"},""" +
                """{"field_id":"15","field_type":"date","value":""}]}""",
        ) {
            RequestsApiImpl(it).updateRequestForm(11, listOf(
                RequestFormValue(11, "dictionary", "1"),
                RequestFormValue(13, "number", "1"),
                RequestFormValue(15, "date", ""),
            ))
        }
        assertEquals(RequestFormUpdate(show = listOf(12, 16), hide = listOf(15)), update)
    }

    @Test
    fun formUpdateNullResultIsNoChangeAndIncompleteFormIsApi101() = runTest {
        val body = """{"changed_field":11,"current_values":[{"field_id":"11","value":"1"}]}"""
        val none = mockExchange("/api/requests/form_update", fixture("requests/form-update-null.json"),
            method = HttpMethod.Post, body = body) {
            RequestsApiImpl(it).updateRequestForm(11, listOf(RequestFormValue(11, "dictionary", "1")))
        }
        assertEquals(RequestFormUpdate(), none)
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/requests/form_update", fixture("requests/form-update-error.json"),
                method = HttpMethod.Post, body = body, status = 400) {
                RequestsApiImpl(it).updateRequestForm(11, listOf(RequestFormValue(11, "dictionary", "1")))
            }
        }
        assertEquals(400, failure.status)
        assertEquals(101, failure.errorCode)
    }

    @Test
    fun detailsExposeFieldsStatusTagAndPrintFiles() = runTest {
        val details = mockExchange("/api/requests/my/7001", fixture("requests/details.json")) {
            RequestsApiImpl(it).getMyRequest(7001)
        }
        assertEquals(RequestDetails(
            requestId = 7001,
            requestName = "Synthetic request",
            requestState = "Synthetic state",
            requestStatus = "Synthetic status",
            requestStatusTag = "processed",
            requestCreateDate = "05.01.2026 09:00",
            enteredFields = listOf(
                RequestEnteredField(11, "Synthetic language", "dictionary", "Synthetic option A"),
                RequestEnteredField(13, "Synthetic copies", "number", "1"),
                RequestEnteredField(15, "Synthetic date", "date", ""),
            ),
            printFiles = listOf(RequestPrintFile("synthetic-ready.pdf", "synthetic/path/ready.pdf")),
        ), details)
        assertEquals(RequestFieldKind.DATE, details.enteredFields[2].kind)
    }

    @Test
    fun detailsInProgressTurnNullsIntoEmptyValues() = runTest {
        val details = mockExchange("/api/requests/my/7002", fixture("requests/details-in-progress.json")) {
            RequestsApiImpl(it).getMyRequest(7002)
        }
        assertEquals("", details.requestStatusTag)
        assertEquals("", details.requestState)
        assertTrue(details.printFiles.isEmpty() && details.enteredFields.isEmpty())
    }

    @Test
    fun downloadReturnsTheBinaryBodyAsIs() = runTest {
        // A small fake payload with bytes that are not valid UTF-8.
        val payload = "%PDF-synthetic\n".encodeToByteArray() + byteArrayOf(0, -1, -2, 0x7f)
        val bytes = mockExchange("/api/requests/my/7001/download", "", responseBytes = payload,
            responseType = ContentType.Application.Pdf) {
            RequestsApiImpl(it).downloadMyRequest(7001)
        }
        assertContentEquals(payload, bytes)
    }

    @Test
    fun downloadErrorsMapLikeJsonCalls() = runTest {
        val api = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/requests/my/7001/download", fixture("requests/error.json"), status = 400) {
                RequestsApiImpl(it).downloadMyRequest(7001)
            }
        }
        assertEquals(100, api.errorCode)
        // An error envelope at HTTP 200 is not returned as file bytes.
        assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/requests/my/7001/download", fixture("requests/error.json")) {
                RequestsApiImpl(it).downloadMyRequest(7001)
            }
        }
        val http = assertFailsWith<MyItmoException.Http> {
            mockExchange("/api/requests/my/7001/download", "", responseBytes = "<html>".encodeToByteArray(),
                responseType = ContentType.Text.Html, status = 404) {
                RequestsApiImpl(it).downloadMyRequest(7001)
            }
        }
        assertEquals(404, http.status)
        assertFailsWith<MyItmoException.Auth> {
            mockExchange("/api/requests/my/7001/download", "", responseBytes = ByteArray(0),
                responseType = ContentType.Application.OctetStream, status = 401) {
                RequestsApiImpl(it).downloadMyRequest(7001)
            }
        }
        assertFailsWith<MyItmoException.Empty> {
            mockExchange("/api/requests/my/7001/download", "", responseBytes = ByteArray(0),
                responseType = ContentType.Application.Pdf) {
                RequestsApiImpl(it).downloadMyRequest(7001)
            }
        }
    }

    @Test
    fun detailsDecodeAFileFieldWithoutDataAndPrintFilesPointToTheRequest() = runTest {
        val details = mockExchange("/api/requests/my/7003", fixture("requests/details-file-field.json")) {
            RequestsApiImpl(it).getMyRequest(7003)
        }
        assertEquals(RequestEnteredField(17, "Synthetic attachment", "file", ""), details.enteredFields[1])
        assertEquals(RequestFieldKind.FILE, details.enteredFields[1].kind)
        assertEquals(listOf(RequestPrintFile("synthetic-request.pdf", "7003")), details.printFiles)
        assertEquals(7003L, details.printFiles.single().downloadId)
    }

    @Test
    fun printFilePathMayBeANumberAndANonNumericPathHasNoDownloadId() {
        val numeric = ItmoApiJson.decodeFromString(RequestPrintFile.serializer(),
            """{"print_file_name":"synthetic.pdf","print_file_path":7004}""")
        assertEquals(RequestPrintFile("synthetic.pdf", "7004"), numeric)
        assertEquals(7004L, numeric.downloadId)
        assertNull(RequestPrintFile("synthetic-ready.pdf", "synthetic/path/ready.pdf").downloadId)
    }

    @Test
    fun printFileDownloadsThroughTheRequestDownload() = runTest {
        val payload = "%PDF-synthetic".encodeToByteArray()
        val file = RequestPrintFile("synthetic-request.pdf", "7003")
        val bytes = mockExchange("/api/requests/my/7003/download", "", responseBytes = payload,
            responseType = ContentType.Application.Pdf) {
            RequestsApiImpl(it).downloadMyRequest(file.downloadId!!)
        }
        assertContentEquals(payload, bytes)
    }

    private val template = RequestTemplate(fieldsData = listOf(
        RequestField(11, "Synthetic language", "dictionary", dictionaryId = 301, initDictionary = RequestOption("1", "Synthetic option A")),
        RequestField(12, "Synthetic places", "dictionary", dictionaryId = 302, multipleChoice = true),
        RequestField(13, "Synthetic copies", "number", defaultValue = "1"),
        RequestField(14, "Synthetic comment", "text"),
        RequestField(15, "Synthetic date", "date"),
        RequestField(16, "Synthetic time", "date_time"),
        RequestField(17, "Synthetic attachment", "file"),
        RequestField(19, "Synthetic other", "synthetic_kind"),
    ))

    private fun field(id: Long): RequestField = template.fieldsData.single { it.fieldId == id }

    @Test
    fun formValuesEncodeEachKindAsTheServerExpects() {
        assertEquals(RequestFormValue(11, "dictionary", "2"), RequestFormValue.option(field(11), RequestOption("2", "Synthetic option B")))
        assertEquals(RequestFormValue(12, "dictionary", "21,22"), RequestFormValue.options(field(12), listOf("21", "22")))
        assertEquals(RequestFormValue(12, "dictionary", ""), RequestFormValue.options(field(12), emptyList()))
        assertEquals(RequestFormValue(13, "number", "3"), RequestFormValue.text(field(13), "3"))
        assertEquals(RequestFormValue(14, "text", "Synthetic text"), RequestFormValue.text(field(14), "Synthetic text"))
        assertEquals(RequestFormValue(19, "synthetic_kind", "x"), RequestFormValue.text(field(19), "x"))
        assertEquals(RequestFormValue(15, "date", "05.03.2026"), RequestFormValue.date(field(15), LocalDate(2026, 3, 5)))
        assertEquals(RequestFormValue(16, "date_time", "05.03.2026 09:07"),
            RequestFormValue.dateTime(field(16), LocalDateTime(2026, 3, 5, 9, 7, 45)))
        assertEquals(RequestFormValue(11, "dictionary", "1"), RequestFormValue.initial(field(11)))
        assertEquals(RequestFormValue(12, "dictionary", ""), RequestFormValue.initial(field(12)))
        assertEquals(RequestFormValue(13, "number", "1"), RequestFormValue.initial(field(13)))
        assertEquals(RequestFormValue(17, "file", ""), RequestFormValue.empty(field(17)))
    }

    @Test
    fun formValueBuildersRejectAnotherKind() {
        assertFailsWith<IllegalArgumentException> { RequestFormValue.text(field(15), "05.03.2026") }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.text(field(17), "synthetic") }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.date(field(16), LocalDate(2026, 3, 5)) }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.dateTime(field(15), LocalDateTime(2026, 3, 5, 9, 7)) }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.options(field(14), listOf("1")) }
        // A single-choice dictionary takes one option.
        assertFailsWith<IllegalArgumentException> { RequestFormValue.options(field(11), listOf("1", "2")) }
    }

    private val sendBody = """{"request_id":9001,"values":[""" +
        """{"field_id":"11","field_type":"dictionary","value":"1"},""" +
        """{"field_id":"15","field_type":"date","value":"05.03.2026"},""" +
        """{"field_id":"16","field_type":"date_time","value":"05.03.2026 09:07"}]}"""

    private val sendValues
        get() = listOf(
            RequestFormValue.initial(field(11)),
            RequestFormValue.date(field(15), LocalDate(2026, 3, 5)),
            RequestFormValue.dateTime(field(16), LocalDateTime(2026, 3, 5, 9, 7)),
        )

    private suspend fun submit(response: String, status: Int = 200): RequestSubmitResult =
        mockExchange("/api/requests/send", response, method = HttpMethod.Post, body = sendBody, status = status) {
            RequestsApiImpl(it).submitRequest(9001, sendValues)
        }

    @Test
    fun submitSendsTheGivenValuesWithTheirTypesAndReturnsTheNewId() = runTest {
        assertEquals(RequestSubmitResult.Submitted(7101), submit(fixture("requests/send.json")))
        // reqId as a numeric string.
        assertEquals(RequestSubmitResult.Submitted(7102), submit("""{"error_code":0,"result":{"reqId":"7102"}}"""))
    }

    @Test
    fun validationErrorsAreInvalidOnHttp200() = runTest {
        val expected = RequestSubmitResult.Invalid(listOf(
            RequestFieldError(13, "Synthetic error A"),
            RequestFieldError(15, "Synthetic error B"),
        ))
        assertEquals(expected, submit(fixture("requests/send-invalid.json")))
        // An error code next to the list does not hide it.
        assertEquals(RequestSubmitResult.Invalid(listOf(RequestFieldError(13, "Synthetic error A"))),
            submit(fixture("requests/send-invalid-error.json")))
    }

    @Test
    fun validationErrorsAreInvalidOnHttp4xxErrorEnvelopes() = runTest {
        val expected = RequestSubmitResult.Invalid(listOf(RequestFieldError(13, "Synthetic error A")))
        for (status in listOf(400, 422)) {
            assertEquals(expected, submit(fixture("requests/send-invalid-error.json"), status))
        }
        assertEquals(RequestSubmitResult.Invalid(listOf(RequestFieldError(13, "Synthetic error A"), RequestFieldError(15, "Synthetic error B"))),
            submit(fixture("requests/send-invalid.json"), 400))
    }

    @Test
    fun submitFailuresWithoutValidationErrorsThrowAsUsual() = runTest {
        val api = assertFailsWith<MyItmoException.Api> { submit(fixture("requests/error.json"), 400) }
        assertEquals(400, api.status)
        assertEquals(100, api.errorCode)
        assertFailsWith<MyItmoException.Api> { submit(fixture("requests/error.json")) }
        // An empty error_list is not a validation answer.
        assertFailsWith<MyItmoException.Api> { submit("""{"error_code":100,"result":{"error_list":[]}}""", 400) }
        assertFailsWith<MyItmoException.Http> { submit("""{"error_code":0,"result":{"error_list":[]}}""", 400) }
        // A server error or an ended session is never read as validation, even with a list.
        assertEquals(500, assertFailsWith<MyItmoException.Api> { submit(fixture("requests/send-invalid-error.json"), 500) }.status)
        assertEquals(500, assertFailsWith<MyItmoException.Http> { submit(fixture("requests/send-invalid.json"), 500) }.status)
        assertFailsWith<MyItmoException.Auth> { submit(fixture("requests/send-invalid.json"), 401) }
        assertFailsWith<MyItmoException.Http> { submit("<html>", 502) }
        assertFailsWith<MyItmoException.Decode> { submit("<html>") }
        // Success without reqId or errors.
        assertFailsWith<MyItmoException.Empty> { submit(fixture("requests/cancel.json")) }
        assertFailsWith<MyItmoException.Empty> { submit("""{"error_code":0,"result":{}}""") }
    }

    @Test
    fun cancelDeletesTheRequestWithoutABody() = runTest {
        mockExchange("/api/requests/my/7001", fixture("requests/cancel.json"), method = HttpMethod.Delete) {
            RequestsApiImpl(it).cancelMyRequest(7001)
        }
        val refusal = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/requests/my/7001", fixture("requests/error.json"), method = HttpMethod.Delete, status = 400) {
                RequestsApiImpl(it).cancelMyRequest(7001)
            }
        }
        assertEquals(100, refusal.errorCode)
    }
}
