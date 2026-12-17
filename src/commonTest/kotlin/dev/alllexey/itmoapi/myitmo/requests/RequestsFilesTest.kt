package dev.alllexey.itmoapi.myitmo.requests

import dev.alllexey.itmoapi.core.ItmoApiJson
import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.testing.fixture
import dev.alllexey.itmoapi.testing.mockExchange
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.*

/** Files, `multiple_field` blocks, block errors and v2 forms: all known only from the site's code. */
class RequestsFilesTest {
    /** One multipart part as sent: its header lines and its body bytes. */
    private class Part(val headers: List<String>, val body: ByteArray)

    private suspend fun singlePart(content: OutgoingContent): Part {
        val type = assertNotNull(content.contentType)
        assertTrue(type.match(ContentType.MultiPart.FormData), "Upload must be multipart/form-data")
        val boundary = assertNotNull(type.parameter("boundary"))
        val bytes = content.toByteArray()
        val text = bytes.decodeToString()
        val open = "--$boundary\r\n"
        val close = "\r\n--$boundary--\r\n"
        assertTrue(text.startsWith(open), "Body must start with the boundary")
        assertEquals(1, text.split("--$boundary").size - 2, "Exactly one part")
        val headerEnd = text.indexOf("\r\n\r\n")
        val headers = text.substring(open.length, headerEnd).split("\r\n")
        // Header text is UTF-8; the body is located by bytes so that binary content stays exact.
        val bodyStart = (text.substring(0, headerEnd) + "\r\n\r\n").encodeToByteArray().size
        val bodyEnd = bytes.size - close.encodeToByteArray().size
        assertEquals(close, bytes.copyOfRange(bodyEnd, bytes.size).decodeToString())
        return Part(headers, bytes.copyOfRange(bodyStart, bodyEnd))
    }

    @Test
    fun uploadSendsOneFilePartAndReturnsTheStoredName() = runTest {
        val payload = "%PDF-synthetic\n".encodeToByteArray() + byteArrayOf(0, -1, 13, 10, 0x7f)
        var part: Part? = null
        val uploaded = mockExchange("/api/requests/upload", fixture("requests/upload.json"), method = HttpMethod.Post,
            rawBody = { part = singlePart(it) }) {
            RequestsApiImpl(it).uploadRequestFile(payload, "Синтетический \"скан\".pdf", "application/pdf")
        }
        assertEquals(RequestUploadedFile("synthetic-upload-0001.pdf"), uploaded)
        val sent = assertNotNull(part)
        assertEquals(
            listOf(
                "Content-Disposition: form-data; name=\"file\"; filename=\"Синтетический %22скан%22.pdf\"",
                "Content-Type: application/pdf",
                "Content-Length: ${payload.size}",
            ),
            sent.headers,
        )
        assertContentEquals(payload, sent.body)
    }

    @Test
    fun uploadDefaultsToOctetStreamAndRejectsLineBreaks() = runTest {
        var part: Part? = null
        mockExchange("/api/requests/upload", fixture("requests/upload.json"), method = HttpMethod.Post,
            rawBody = { part = singlePart(it) }) {
            RequestsApiImpl(it).uploadRequestFile(byteArrayOf(1, 2), "synthetic.bin")
        }
        assertTrue("Content-Type: application/octet-stream" in assertNotNull(part).headers)
        mockExchange("/api/requests/upload", fixture("requests/upload.json"), method = HttpMethod.Post, rawBody = {}) {
            val api = RequestsApiImpl(it)
            assertFailsWith<IllegalArgumentException> { api.uploadRequestFile(byteArrayOf(1), "a\r\nb.pdf") }
            assertFailsWith<IllegalArgumentException> { api.uploadRequestFile(byteArrayOf(1), "a.pdf", "text/plain\nX: y") }
            // The one exchange this helper expects.
            api.uploadRequestFile(byteArrayOf(1), "a.pdf")
        }
    }

    @Test
    fun uploadFailuresThrow() = runTest {
        suspend fun upload(response: String, status: Int = 200) =
            mockExchange("/api/requests/upload", response, method = HttpMethod.Post, status = status, rawBody = {}) {
                RequestsApiImpl(it).uploadRequestFile(byteArrayOf(1), "synthetic.pdf")
            }
        assertEquals(100, assertFailsWith<MyItmoException.Api> { upload(fixture("requests/error.json"), 400) }.errorCode)
        assertEquals(100, assertFailsWith<MyItmoException.Api> { upload(fixture("requests/error.json")) }.errorCode)
        assertFailsWith<MyItmoException.Empty> { upload("""{"error_code":0,"result":{"name":""}}""") }
        assertFailsWith<MyItmoException.Empty> { upload("""{"error_code":0,"result":{}}""") }
        assertFailsWith<MyItmoException.Empty> { upload("""{"error_code":0,"result":null}""") }
        assertFailsWith<MyItmoException.Auth> { upload("{}", 401) }
        assertEquals(413, assertFailsWith<MyItmoException.Http> { upload("<html>", 413) }.status)
    }

    @Test
    fun templateWithBlocksDecodesSubFieldsLimitsAndFiles() = runTest {
        val template = mockExchange("/api/requests/9003", fixture("requests/template-blocks.json")) {
            RequestsApiImpl(it).getRequestTemplate(9003)
        }
        assertEquals(listOf(RequestTemplateFile("601", "synthetic-form.docx")), template.templateFiles)
        val fields = template.fieldsData.associateBy { it.fieldId }
        assertEquals(RequestFieldKind.FILE, fields.getValue(22).kind)
        assertTrue(fields.getValue(22).multipleFieldData.isEmpty())
        assertNull(fields.getValue(22).multipleFieldMaxBlock)

        val block = fields.getValue(23)
        assertEquals(3, block.multipleFieldMaxBlock)
        assertEquals(
            listOf(
                RequestSubField("Synthetic title", "text", required = true, notice = "Synthetic notice", size = "S"),
                RequestSubField("Synthetic points", "number", required = false),
                RequestSubField("Synthetic day", "date", required = true),
                RequestSubField("Synthetic kind", "dictionary", required = true, dictionary = 402, dependsId = 21),
                RequestSubField("Synthetic proof", "file"),
                RequestSubField("Synthetic future", "synthetic_sub_kind"),
            ),
            block.multipleFieldData,
        )
        assertEquals(
            listOf(RequestSubFieldKind.TEXT, RequestSubFieldKind.NUMBER, RequestSubFieldKind.DATE,
                RequestSubFieldKind.DICTIONARY, RequestSubFieldKind.FILE, RequestSubFieldKind.UNKNOWN),
            block.multipleFieldData.map { it.kind },
        )
        // An explicit null is no limit.
        assertNull(fields.getValue(24).multipleFieldMaxBlock)
        assertEquals(1, fields.getValue(24).multipleFieldData.size)
    }

    @Test
    fun subFieldDictionaryIsAskedWithTheParentFieldAndTheTopLevelValue() = runTest {
        val options = mockExchange(
            "/api/requests/dict/402",
            fixture("requests/dictionary.json"),
            query = mapOf("field" to listOf("23"), "q" to listOf("syn"), "dep" to listOf("7")),
        ) {
            RequestsApiImpl(it).getRequestDictionary(402, fieldId = 23, query = "syn", dependsOn = "7")
        }
        assertEquals(2, options.size)
    }

    private val file = RequestField(22, "Synthetic scan", "file")
    private val block = RequestField(
        23, "Synthetic achievement", "multiple_field",
        multipleFieldData = listOf(
            RequestSubField("Synthetic title", "text"),
            RequestSubField("Synthetic day", "date"),
            RequestSubField("Synthetic kind", "dictionary", dictionary = 402),
            RequestSubField("Synthetic proof", "file"),
        ),
        multipleFieldMaxBlock = 2,
    )
    private val places = RequestField(12, "Synthetic places", "dictionary", dictionaryId = 302, multipleChoice = true)

    @Test
    fun fileBlocksAndSeveralOptionsEncodeAsTheSiteSendsThem() {
        assertEquals(RequestFormValue(22, "file", "synthetic-upload-0001.pdf"),
            RequestFormValue.file(file, "synthetic-upload-0001.pdf"))
        assertEquals(RequestFormValue(22, "file", ""), RequestFormValue.file(file, ""))
        assertEquals(RequestFormValue(12, "dictionary", "21,22,23"), RequestFormValue.options(places, listOf("21", "22", "23")))
        assertEquals("05.03.2026", RequestFormValue.dateText(LocalDate(2026, 3, 5)))

        val value = RequestFormValue.blocks(block, listOf(
            listOf("Математика \"олимп\"\\", RequestFormValue.dateText(LocalDate(2026, 3, 5)), "31", "synthetic-upload-0001.pdf"),
            listOf("line\nbreak\t/", "", "", ""),
        ))
        // The same text JSON.stringify gives in the browser.
        assertEquals(
            """[["Математика \"олимп\"\\","05.03.2026","31","synthetic-upload-0001.pdf"],["line\nbreak\t/","","",""]]""",
            value.value,
        )
        assertEquals(RequestFormValue(23, "multiple_field", "[[\"\",\"\",\"\",\"\"]]"), RequestFormValue.empty(block))
        assertEquals(RequestFormValue.empty(block), RequestFormValue.initial(block))
        // Unknown sub-fields: one empty block, and any width is accepted.
        val unknownWidth = RequestField(24, "Synthetic", "multiple_field")
        assertEquals("[[]]", RequestFormValue.empty(unknownWidth).value)
        assertEquals("[[\"a\"],[\"b\",\"c\"]]", RequestFormValue.blocks(unknownWidth, listOf(listOf("a"), listOf("b", "c"))).value)
    }

    @Test
    fun fileAndBlockBuildersRejectWrongShapes() {
        assertFailsWith<IllegalArgumentException> { RequestFormValue.file(block, "x") }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.blocks(file, listOf(listOf("x"))) }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.blocks(block, emptyList()) }
        assertFailsWith<IllegalArgumentException> { RequestFormValue.blocks(block, listOf(listOf("a", "b", "c"))) }
        val row = listOf("", "", "", "")
        assertFailsWith<IllegalArgumentException> { RequestFormValue.blocks(block, listOf(row, row, row)) }
    }

    @Test
    fun submitAndFormUpdateCarryFileAndBlockValuesAsStrings() = runTest {
        val values = listOf(
            RequestFormValue.file(file, "synthetic-upload-0001.pdf"),
            RequestFormValue.blocks(block, listOf(listOf("A", "05.03.2026", "31", ""))),
        )
        val blocksJson = """[[\"A\",\"05.03.2026\",\"31\",\"\"]]"""
        val sent = mockExchange("/api/requests/send", fixture("requests/send.json"), method = HttpMethod.Post,
            body = """{"request_id":9003,"values":[""" +
                """{"field_id":"22","field_type":"file","value":"synthetic-upload-0001.pdf"},""" +
                """{"field_id":"23","field_type":"multiple_field","value":"$blocksJson"}]}""") {
            RequestsApiImpl(it).submitRequest(9003, values)
        }
        assertEquals(RequestSubmitResult.Submitted(7101), sent)
        mockExchange("/api/requests/form_update", fixture("requests/form-update.json"), method = HttpMethod.Post,
            body = """{"changed_field":22,"current_values":[""" +
                """{"field_id":"22","field_type":"file","value":"synthetic-upload-0001.pdf"},""" +
                """{"field_id":"23","field_type":"multiple_field","value":"$blocksJson"}]}""") {
            RequestsApiImpl(it).updateRequestForm(22, values)
        }
    }

    @Test
    fun blockErrorsKeepPartAndSubFieldNumbers() = runTest {
        val result = mockExchange("/api/requests/send", fixture("requests/send-invalid-blocks.json"),
            method = HttpMethod.Post, status = 400, body = """{"request_id":9003,"values":[]}""") {
            RequestsApiImpl(it).submitRequest(9003, emptyList())
        }
        assertEquals(RequestSubmitResult.Invalid(listOf(
            RequestFieldError(22, "Synthetic error A"),
            RequestFieldError(23, "", listOf(
                RequestBlockError(1, 1, "Synthetic error B"),
                RequestBlockError(2, null, "Synthetic error C"),
            )),
        )), result)
    }

    @Test
    fun anUnexpectedObjListShapeNeverHidesTheFieldErrors() = runTest {
        val response = """{"error_code":112,"result":{"error_list":[""" +
            """{"id":22,"error_info":{"text":"Synthetic A","obj_list":{"x":1}}},""" +
            """{"id":23,"error_info":{"text":"","obj_list":["x",{"part_number":"2","error_text":"Synthetic B"},{"part_number":[]}]}}]}}"""
        val result = mockExchange("/api/requests/send", response, method = HttpMethod.Post, status = 400,
            body = """{"request_id":9003,"values":[]}""") {
            RequestsApiImpl(it).submitRequest(9003, emptyList())
        }
        assertEquals(RequestSubmitResult.Invalid(listOf(
            RequestFieldError(22, "Synthetic A"),
            RequestFieldError(23, "", listOf(RequestBlockError(2, null, "Synthetic B"))),
        )), result)
    }

    @Test
    fun detailsKeepTheStoredFileAndTheEnteredBlocks() = runTest {
        val details = mockExchange("/api/requests/my/7004", fixture("requests/details-files.json")) {
            RequestsApiImpl(it).getMyRequest(7004)
        }
        assertEquals(RequestEnteredField(22, "Synthetic scan", "file", "synthetic-stored-0001", "synthetic-scan.pdf"),
            details.enteredFields[0])
        val blocks = details.enteredFields[1]
        assertEquals(RequestFieldKind.MULTIPLE_FIELD, blocks.kind)
        assertEquals("", blocks.data)
        assertEquals(RequestEnteredBlocks(
            listOf(RequestEnteredBlockHeader("Synthetic title"), RequestEnteredBlockHeader("Synthetic points")),
            listOf(listOf("Synthetic first", "5"), listOf("Synthetic second", null)),
        ), blocks.multipleData)
        assertNull(details.enteredFields[0].multipleData)
    }

    @Test
    fun templateAndEnteredFilesDownloadAsRawBytes() = runTest {
        val payload = "%PDF-synthetic".encodeToByteArray() + byteArrayOf(0, -1)
        val template = mockExchange("/api/requests/file/601", "", responseBytes = payload,
            responseType = ContentType.Application.OctetStream) {
            RequestsApiImpl(it).downloadRequestTemplateFile("601")
        }
        assertContentEquals(payload, template)
        val entered = mockExchange("/api/requests/files/my/synthetic-stored-0001", "", responseBytes = payload,
            responseType = ContentType.Application.Pdf) {
            RequestsApiImpl(it).downloadMyRequestFile("synthetic-stored-0001")
        }
        assertContentEquals(payload, entered)
        // A slash separates segments, as on the site; other characters are percent-encoded.
        mockExchange("/api/requests/files/my/synthetic/stored%20file.pdf", "", responseBytes = payload,
            responseType = ContentType.Application.Pdf) {
            RequestsApiImpl(it).downloadMyRequestFile("synthetic/stored file.pdf")
        }
    }

    @Test
    fun fileDownloadFailuresMapLikeOtherDownloads() = runTest {
        suspend fun template(response: String, status: Int = 200, bytes: ByteArray? = null,
                             type: ContentType = ContentType.Application.Json) =
            mockExchange("/api/requests/file/601", response, status = status, responseBytes = bytes, responseType = type) {
                RequestsApiImpl(it).downloadRequestTemplateFile("601")
            }
        assertFailsWith<MyItmoException.Api> { template(fixture("requests/error.json"), 400) }
        assertFailsWith<MyItmoException.Api> { template(fixture("requests/error.json")) }
        // The server is reported to answer an unknown id with HTTP 200 and an empty body.
        assertFailsWith<MyItmoException.Empty> { template("", bytes = ByteArray(0), type = ContentType.Application.OctetStream) }
        assertFailsWith<MyItmoException.Auth> { template("", 401, ByteArray(0), ContentType.Application.OctetStream) }
        assertEquals(404, assertFailsWith<MyItmoException.Http> {
            template("", 404, "<html>".encodeToByteArray(), ContentType.Text.Html)
        }.status)
        assertFailsWith<MyItmoException.Empty> {
            mockExchange("/api/requests/files/my/synthetic-stored-0001", "", responseBytes = ByteArray(0),
                responseType = ContentType.Application.OctetStream) {
                RequestsApiImpl(it).downloadMyRequestFile("synthetic-stored-0001")
            }
        }
    }

    @Test
    fun filePathsThatLeaveTheirDirectoryAreRejectedBeforeAnyCall() = runTest {
        // The helper expects one exchange; every rejected path throws before reaching the engine.
        mockExchange("/api/requests/file/601", "", responseBytes = byteArrayOf(1), responseType = ContentType.Application.OctetStream) {
            val api = RequestsApiImpl(it)
            for (bad in listOf("", "..", ".", "../my/7001", "a//b", "a/", "/a")) {
                assertFailsWith<IllegalArgumentException> { api.downloadRequestTemplateFile(bad) }
                assertFailsWith<IllegalArgumentException> { api.downloadMyRequestFile(bad) }
            }
            api.downloadRequestTemplateFile("601")
        }
    }

    @Test
    fun v2FormsListCategoriesWithFormAliases() = runTest {
        val categories = mockExchange("/api/requests/v2/forms", fixture("requests/forms-v2.json")) {
            RequestsApiImpl(it).getRequestFormsV2()
        }
        assertEquals(listOf(
            RequestV2Category(31, "synthetic-category", "Synthetic v2 category", "synthetic-icon", "synthetic-color", 2,
                listOf(RequestV2Form("41", "Synthetic v2 form", "Synthetic description", 3, "p900"))),
            RequestV2Category(32, "synthetic-empty", "Synthetic empty", "synthetic-icon", "synthetic-color", null, emptyList()),
        ), categories)
        // A string id, which the site's code also handles, is kept as is.
        assertEquals("p901", ItmoApiJson.decodeFromString(RequestV2Form.serializer(), """{"id":"p901","alias":"p901"}""").id)
    }

    @Test
    fun v2FormsErrorsThrow() = runTest {
        // v2 sends string error codes such as access_denied; they are not numeric codes, so the status decides.
        assertEquals(403, assertFailsWith<MyItmoException.Http> {
            mockExchange("/api/requests/v2/forms", """{"error_code":"access_denied","error_message":"x","result":null}""", status = 403) {
                RequestsApiImpl(it).getRequestFormsV2()
            }
        }.status)
        assertFailsWith<MyItmoException.Empty> {
            mockExchange("/api/requests/v2/forms", """{"error_code":null,"result":null}""") {
                RequestsApiImpl(it).getRequestFormsV2()
            }
        }
    }
}
