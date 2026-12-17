# Changelog

## 2.9.0 - 2026-12-17

Election write results and the timetable of elective flows.

- Election: `changeSelectedFlows` and `changeSelectedDisciplines` return
  `ChangeResult` instead of `Unit`: the flows selected after the write
  (`order/change`) or assigned by the server for the new disciplines
  (`order/`). The result is read field by field and never fails the call: a
  null or unexpected `result` gives `ChangeResult.flows == null`, which differs
  from an empty list. `BlockingElection` returns the same.
- Election: `ChangeResult.flows` is `List<Long>?` (was `List<Long>` defaulting
  to empty).
- Election: when the elective flows meet, before enrollment.
  `getFlowTimeline(flowId)` gives the weeks a flow has lessons (the Monday of
  each week), `getCombinedSchedule(flowIds, dateStart, dateEnd)` the lessons of
  a set of flows in a date range with time, room and teacher
  (`ElectionScheduleLesson`), `getFlowIntersections(flowIds)` the server's
  clashes between a set of flows over the semester (`FlowIntersection`).
  `BlockingElection` mirrors them, with `java.time.LocalDate` dates.
- Election: `getFlowGroupLimits()` returns the capacity of each discipline card
  by `groupFlow`, in the same `FlowLimit` shape as `getFlowLimits()`.

## 2.8.0 - 2026-12-17

Scholarship payouts and assigned scholarships.

- Finances: `getScholarshipPayouts()` (`GET /api/finances/scholarship/income`)
  returns the whole payout history as `ScholarshipPayout`: the payment date as
  a Moscow `LocalDate` and `ScholarshipPayment` with the credited amounts
  (`income`) and their breakdown by accrual kind (`incomeDetails`), both
  `ScholarshipPayoutItem` with the sum in rubles and the server-masked account
  (`maskedAccount`, hidden from `toString()`).
- Finances: `getScholarshipAssignments()` (`GET /api/finances/scholarship/account`)
  returns the assigned scholarships as `ScholarshipAssignment` (`sum`,
  `paymentItems` of `ScholarshipAssignmentPeriod` with `dateStart` and
  `dateEnd`). The shape is known only from the site's code, not from a live
  non-empty answer, so it is read tolerantly: missing or unreadable values are
  null or empty, and a null or non-array result is an empty list.

## 2.7.0 - 2026-12-17

Files and repeatable blocks in requests.

- `BookingRoomGroup.canBookUnconfirmed` is documented: in such a group another
  person's booking that is not agreed does not occupy the room. It is not a
  "no approval" flag.
- Requests: every v1 template can be filed. `requests.uploadRequestFile(bytes,
  fileName, contentType)` stores a file (`POST /api/requests/upload`, multipart
  part `file`) and returns `RequestUploadedFile`; `RequestFormValue.file` puts
  its name into a `file` field. `RequestField.multipleFieldData`
  (`RequestSubField`, `RequestSubFieldKind`) and `multipleFieldMaxBlock`
  describe `multiple_field` blocks, and `RequestFormValue.blocks` encodes them
  as the JSON text the site sends; `RequestFormValue.dateText` formats a date
  sub-value. `RequestFormValue.empty` and `initial` now give a `multiple_field`
  one block of empty sub-values, as the site sends, instead of "".
- Requests: `RequestFieldError.blockErrors` (`RequestBlockError`: block and
  sub-field numbers) keeps `error_info.obj_list`; an unexpected shape of it is
  read as an empty list.
- Requests: `downloadRequestTemplateFile(fileId)` (`GET /api/requests/file/{id}`)
  for `RequestTemplate.templateFiles`, and `downloadMyRequestFile(data)`
  (`GET /api/requests/files/my/{data}`) for a `file` field of a filed request;
  `RequestEnteredField.fileName` and `multipleData` (`RequestEnteredBlocks`).
- Requests: `getRequestFormsV2()` lists the v2 forms by category
  (`RequestV2Category`, `RequestV2Form` with `alias`); their SurveyJS schema and
  filing are not modelled.
- Everything in the four entries above except the v2 list is known only from
  the site's code, not from a live call.

## 2.6.0 - 2026-12-15

Room booking and the write side of requests.

- Add `itmo.booking` (`BookingApi`, `BlockingBooking`): room groups and categories
  with the booking horizon, rooms of a category, their bookings on a date, room
  search, the contact phone, frequent event names (`getPopularEventNames`), the
  user's bookings with their co-bookers, the status dictionary, and creating
  (`createBooking`), changing (`updateBooking`) and cancelling
  (`cancelBooking`) a booking. `createBooking` returns a `CreateBookingResult`:
  `Created` with the new booking's id and status, or `TooLate` / `TooEarly`,
  the start date refusals the server sends as HTTP 500; any other HTTP 500
  stays `MyItmoException.Http`. `cancelBooking` returns a
  `CancelBookingResult`: `Cancelled`, or `AlreadyCancelled` for the HTTP 400
  `already_cancelled_booking` refusal. The server checks nothing but the start
  date (checked on a live account on 2026-12-14): overlaps, the time window, the
  order of start and end, capacity and the phone format are left to the app.
  Co-bookers go as ISU numbers, the site's format, which the server accepts.
  `NewRoomBooking.formatPhone` turns the stored `+7XXXXXXXXXX` into the
  `+7 (XXX) XXX-XX-XX` of the form. Equipment, technical support and
  `updateBooking` follow the site's code and were not called live.
- Requests: read the catalog and forms. `requests.getRequestCatalog()`,
  `getRequestTemplate(templateId)` (fields, `userCanApplyNow` and the reason),
  `getRequestDictionary(dictionaryId, fieldId, query, dependsOn)` and
  `updateRequestForm(changedFieldId, currentValues)` (field visibility, no side
  effects). `RequestField.kind` is a `RequestFieldKind`; a field type the
  library does not know is `UNKNOWN`, not a decode failure.
- Requests: `requests.getMyRequest(requestId)` (entered fields, status texts,
  `requestStatusTag`, print files) and `requests.downloadMyRequest(requestId)`,
  the application PDF as a `ByteArray`.
- `RequestSummary.templateId`: the template a request was filed from, null when
  the server omits it.
- Requests: submit and cancel. `requests.submitRequest(templateId, values)`
  returns `RequestSubmitResult.Submitted(requestId)` or `Invalid(errors)`, the
  field errors of `result.error_list` that the server answers with HTTP 400 and
  code 112 (field id and reason). `requests.cancelMyRequest(requestId)`
  withdraws a request (irreversible). `file` and `multiple_field` values are not
  supported.
- `RequestFormValue.text`, `date`, `dateTime`, `option`, `options`, `initial`
  and `empty` encode field values as the server expects (`DD.MM.YYYY`,
  `DD.MM.YYYY HH:mm`, comma-joined option ids) for `updateRequestForm` and
  `submitRequest`.
- Print files download: `print_file_path` is the request id, so
  `downloadMyRequest(printFile.downloadId)` gets the file. `RequestPrintFile`
  also reads a numeric `print_file_path`.
- A `file` field of `RequestDetails.enteredFields` without `data` decodes with
  an empty `data` (covered by a test).
- Specification: the validation answer of `send` (HTTP 400, code 112,
  `error_list[{id, error_info: {text}}]`, checked live), the one known status
  mapping (`status` 1 is `processed`), the print file download, `file` fields
  without `data`, and the empty HTTP 200 answers of `file/{id}` and
  `files/my/{id}` for an id that is not the user's.

## 2.5.2 - 2026-12-09

Sport enrollment answers as the server gives them (checked on a live account on
2026-12-07).

- `sport.signInLesson` reads the refusal My ITMO sends on HTTP 400 with code
  137: it was `RetryLater`, now it is `Full` or `Rejected`. `Full` is "no free
  places" as the only reason, with or without context after it; any other
  reason, alone or next to it, is `Rejected`. HTTP 400 with another code and
  HTTP 5xx stay `RetryLater`.
- `sport.signOutLessons` returns an empty list for the null result the server
  answers a withdrawal with; 2.5.0 and 2.5.1 threw `MyItmoException.Empty` for
  a successful withdrawal.
- Specification: the enrollment and withdrawal codes (137, 138 on HTTP 400), the
  refusal reasons, answers to unknown lesson ids and to simultaneous requests
  for one lesson.

## 2.5.1 - 2026-11-19

A successful answer without its payload is no longer reported as a decode
failure.

- Add `MyItmoException.Empty`: the server answered success without the payload
  the call returns (for example `result: null` where an object is expected).
  2.5.0 threw `Decode` for this, the same as for an unreadable body; `Decode`
  now means only that the body could not be decoded.
- `qr.getQrCode()` returns `QrData?`: null when the service answers without a
  pass (no `response`, or an empty `qr_hex`) instead of throwing.

## 2.5.0 - 2026-11-18

Breaking: My ITMO calls return the payload, not an envelope.

- Every method of the My ITMO areas returns its payload directly:
  `schedule.getPersonalSchedule(from, to)` is a `List<Schedule>`, not a
  `DataResponse<List<Schedule>>`. `ResultResponse`, `DataResponse` and
  `SimpleResponse` are internal now. Errors are unchanged: the call itself
  already threw `MyItmoException.Api` for a nonzero error code.
- "Nothing" is a value, not a decode failure: `dormitory.getDormitoryStatus()`
  returns `DormitoryStatus?` (null without a dormitory application), and
  `getTuitionContracts`, `getTuitionPayments`, `getDormitoryContractPeriods` and
  `getDormitoryContracts` return an empty list for a null result.
- `election.changeSelectedFlows`, `clearAllSelectedFlows` and
  `changeSelectedDisciplines` return `Unit`; their result had no stable shape.
- Add `MyItmo.logout()` and `TokenManager.logout()`: end the ITMO.ID session of
  the stored refresh token and clear the stored snapshot (`MyItmo.logout()` also
  clears the BARS session and the sign-in cookies). The local session is cleared
  even when the server call fails; that failure is rethrown.
- Add `MyItmo.hasSession()`: a stored session with an unexpired refresh token,
  without a network call.
- Add `MyItmo.loginOrResume(username, password, storage)`: uses the stored
  session while it can still be refreshed, otherwise signs in with the password.
- Add `BlockingMyItmo` (JVM, package `blocking`): the same areas, methods and
  BARS without coroutines, for Java. Date parameters are `java.time.LocalDate`.
  `Blocking.call` stays for everything else.
- Rename `MyItmo.studyplan` and `MyItmoClient.studyplan` to `studyPlan`.
- Merge `SportRemainingApi` into `SportApi`; the methods are the same.
- Remove `requireResult()`: there is no envelope to unwrap, drop the call.
- Rename the artifact from `dev.alllexey:my-itmo-api-kmp` to
  `dev.alllexey:my-itmo-api`, the coordinates of the removed 1.x library.
  Versions up to 2.4.0 stay under the old name.
- Maven projects can depend on `my-itmo-api` itself: its POM now depends on
  `my-itmo-api-jvm`, so the `-jvm` suffix is not needed there. Gradle consumers
  resolve the same name through module metadata, as before.
- Remove the 1.x Java library (`dev.alllexey:my-itmo-api`) from the repository.
  Its versions up to 1.8.2 stay on Maven Central and its sources in the `1.8.2` tag. The 2.x build
  moved from `kmp/` to the repository root.
- Add `spec/`: a language-neutral description of the ITMO APIs (sign-in, hosts,
  conventions, services, OpenAPI specifications with examples), moved here from
  itmo-mcp.

## 2.4.0 - 2026-11-08

Additive: read-only dormitory and tuition calls on my.itmo.ru. Settlement
registration, cancellation, category change and payment sessions are not exposed.

- Add `DormitoryApi` (`MyItmoClient.dormitory`, `MyItmo.dormitory`):
  `getDormitoryStatus()` (`GET /api/dormitory/status/full`) into
  `DormitoryStatus` (`statusId` 1-4, `queuePlace`, `dormType`,
  `assignedDormitory` with address and HTML `settlementProcedureText`; a null
  result means no dormitory application), `getDormitoryContractPeriods()`
  (`GET /api/dormitory/payments/contracts/periods`) into
  `DormitoryContractPeriod`, `getDormitoryContracts(dateFrom, dateTo)`
  (`GET /api/dormitory/payments/contracts?from&to`) into `DormitoryContract`
  with `balance` and `DormitoryPayment`s, and `getDormitoryDocuments()`
  (`GET /api/dormitory/documents`) into `DormitoryDocument`.
- Add tuition reads to `FinancesApi`: `getTuitionAvailability()`
  (`GET /api/finances/edupayments/availability`, a boolean),
  `getTuitionContracts()` (`GET /api/finances/edupayments/contracts`) into
  `TuitionContract`, and `getTuitionPayments()`
  (`GET /api/finances/edupayments/payments`) into `TuitionPaymentContract` with
  `TuitionPayment`s. State-funded students get empty lists (a null result is
  allowed too). Non-empty tuition answers have not been observed yet; their
  fields follow the my.itmo site and the dormitory agreement shape.

## 2.3.1 - 2026-10-23

- Fix `ItmoIdSessions.end` refusing base64url session ids: ITMO.ID's `sid`s are 24
  base64url characters and may contain `_`, which threw `IllegalArgumentException`
  before any request, so such a session was never ended.

## 2.3.0 - 2026-10-22

Additive: ITMO.ID sessions, as id.itmo.ru `/activity` shows and ends them.

- Add `ItmoIdClient.logout(refreshToken)`: the OIDC logout
  (`POST <issuer>/protocol/openid-connect/logout`, observed 204). It ends exactly
  the session of that refresh token; other sessions live. OAuth errors are
  `Auth`, server and network failures stay `Http`/`Network`.
  `ItmoIdConfiguration.logoutEndpoint` is its address.
- Add `TokenSet.sessionId`: the `sid` claim of the ID token (null without one),
  the id `ItmoIdSessions` uses. The signature is not checked.
- Add `ItmoIdSessions(engine, clock)` over the id.itmo.ru front's public client
  `profile`: `profileToken(cookieHeader)` gets its access token silently from a
  live SSO cookie (PKCE, no redirects followed, code checked against state and
  redirect; null for a dead cookie), `list(bearer)` reads
  `GET /api/profile/sessions` into `ItmoIdSession` (`sid`, `started`,
  `lastAccess`, `expires`, `os`, `browser`, `ipAddress`, `mobile`), and
  `end(bearer, sid)` sends `DELETE /api/account/sessions/{sid}` (204 and 404
  are success). A MyITMO bearer gets 401 there, which is `Auth`.
- Add `ItmoSessionLabel`: `browserUserAgent(platform)` (desktop Chrome 155 for
  Linux, macOS or Windows) and `botUserAgent(client, name, version, platform)`
  (`ITMO Widgets <client> <name> bot/<version> (<os>)`, which ITMO.ID shows as
  is), since the sign-in User-Agent fixes a session's label for its whole life.

## 2.2.0 - 2026-10-17

- Add `ScheduleApi.getTeacherSchedule(isu, dateStart, dateEnd)`:
  `GET /api/schedule/teacher/{isu}`, the lessons a teacher gives in the same
  `Schedule` day model as the personal schedule. An ISU that teaches nothing
  in the range answers with days without lessons; lessons at the same time for
  several groups come as separate lessons.
- Document the observed `work_type_id` 9 (graded credit) and 131 (meeting, a
  room reservation) and `flow_type_id` 9 (online lessons in teacher schedules,
  meaning unknown).

## 2.1.1 - 2026-10-17

- Add `normalizedSportLessonEnd` and `SportLesson.normalizedDateEnd` /
  `ChosenSportLesson.normalizedDateEnd`: My ITMO sends some lessons with a
  `date_end` on the wrong date (observed: a weekly series ending two days
  before it starts). An end not after the start or on another Moscow date is
  rebuilt on the start's Moscow date from the time slot end (else the raw time
  of day) and must be 15 minutes to 6 hours after the start, otherwise null.
  `dateEnd` keeps the raw value.

## 2.1.0 - 2026-10-12

Additive: existing types and the advanced setup are unchanged.

- Add `MyItmo`, a quick-start facade over `MyItmoClient` that owns its engine:
  `MyItmo.login(username, password)` (the 1.x ITMO.ID form flow with PKCE; the
  form action must be on the issuer host, credentials are never stored),
  `MyItmo.fromRefreshToken(token)` and `MyItmo.fromStorage(storage)`, every
  MyITMO area as a property, `close()`/`use`.
- `MyItmo.bars` gets and renews its BARS session from the ITMO.ID cookies of
  `MyItmo.login`, kept in that object only.
- Add `InMemoryTokenStorage` (the `MyItmo` default) and, on the JVM,
  `FileTokenStorage` (atomic, owner-only file).
- Add `Blocking.call` on the JVM to call suspend functions from Java;
  `MyItmo` factories are `@JvmStatic` with Java overloads.
- Publish ktor-client-core, kotlinx-datetime and kotlinx-serialization-json as
  `api` dependencies: their types are in the public API (engines, `LocalDate`,
  `JsonElement`), so consumers no longer add them by hand.
- README: a three-step quick start for Kotlin/JVM, Java and Android, sections on
  token storage, errors, Moscow time, BARS, advanced setup and a 1.x mapping;
  the Java and Android samples are compiled by the tests too.
- Add `SportApi.signInLesson(lessonId)` returning `SportSignResult`: `Booked`,
  `Full` (the legacy "no free places" refusal with its context), `Rejected`
  (another MyITMO refusal on HTTP 2xx, such as code 137) or `RetryLater` (no
  decision: network, non-2xx status, session or access codes, missing result).
  A default method over `signInLessons`, so existing implementations compile.

### Also since 2.0.0 (2.0.1 was never released)

- Add `LICENSE` (MIT, as declared in the POMs) and a contributor section in the
  README; `scripts/verify.sh` runs without build-slot tooling outside this
  machine. Drop internal planning IDs from KDoc and comments.
- Restructure the README after the 1.x one: features, requirements, setup,
  authentication, API usage, BARS and notes.
- Build each MyITMO request path once in the transport instead of overwriting
  it per call; request URLs are unchanged.
- Drop the test-only comparison with the 1.8.2 artifact and the generated
  member map in `docs/migration.md`; `FixtureDecodeTest` decodes every endpoint
  fixture into its 2.x model. Merge the MockEngine test helpers.
- Add `CONTRIBUTING.md` and a single fixture README; shorten `AGENTS.md`.
- Behaviour change: HTTP 403 from MyITMO or BARS is now `MyItmoException.Http(403)`,
  not `Auth`; only 401 means the session has ended (as in 1.x BARS). Consumers
  that signed the user out on 403 now keep the session.
- A `TokenManager` whose refresh is rejected re-reads storage and uses a
  snapshot another manager on the same storage rotated meanwhile, instead of
  failing with `Auth`. A shared `TokenRefreshGuard` is still required.
- Add `core.MOSCOW` (Europe/Moscow) and document that instants are shown in it
  and that HH:mm schedule strings are already Moscow time.

## 2.0.0 - 2026-10-10

- Add the separate Kotlin Multiplatform client in `kmp/` for JVM/Android and
  iOS, with suspend ITMO.ID, MyITMO and BARS APIs under `dev.alllexey.itmoapi`.
- Inject engines, time and consumer-owned atomic token/session storage. Add
  typed failures, coalesced refresh and isolated BARS cookie replay without
  password login, shared-client SSO or `obtainCodeFromSession`.
- Cover ported models/endpoints with synthetic tests comparing them with
  1.8.2, including model/member completeness and documentation checks.
- Document 2.x first in the Russian README, with compiled/executed examples,
  and provide an English migration guide with the full generated member map.
- Keep 1.x compatible in the root as `dev.alllexey:my-itmo-api`.

## 1.8.3 - unreleased

- Reject unsuccessful HTTP responses, OAuth errors and incomplete/malformed token
  payloads before updating `Storage`, for both code exchange and refresh. Refresh
  failures remain `TokenRefreshException`; transport failures retain their cause.
- Redact `TokenResponse`, `RuntimeStorage` and `RuntimeBarsStorage` string
  representations. Invalid API error JSON becomes `ApiException` without echoing
  the response body.
- Keep Java 8 compatibility with `maven.compiler.release=8`, make Lombok a
  build-only dependency and align delombok with 1.18.38. Add the Maven 3.9.11
  script-only wrapper; sign only under the owner-run `release` profile on JDK 17.
- Remove the unused shade/release plugins and the assembly plugin. The previously
  published Maven Central `jar-with-dependencies` classifier is no longer built
  or published; main, sources and Javadoc JARs remain.

## 1.8.2 - 2026-10-03

### 2026-09-30

- `BarsAuthHelper.requestCodeWithCookies(state, cookieHeader)` requests a BARS
  authorization code with ITMO.ID session cookies held by the caller (for
  example a WebView cookie store): one request, no redirects followed, the body
  is not read and the client's cookie jar is untouched. `BarsSessionCode`
  tells a code (`CODE`) from a required login (`LOGIN_REQUIRED`), a foreign or
  unusable redirect (`REJECTED`) and a server failure (`HTTP_ERROR`), and
  returns the response's `Set-Cookie` values. `obtainCodeFromSession` is
  unchanged. Released in 1.8.2.

### 2026-09-28

- Documented observed `getPersonality` response shapes and nullable fields for
  student, staff and service profiles, including numeric ISU, boolean exchange
  status, null photos and empty collections. Unknown fields remain untyped.
- Synthetic Gson and MockWebServer tests cover those shapes, the ISU path and
  Russian `Accept-Language`. The observed missing-person HTTP 400 with numeric
  `error_code=100` and explicit `result=null` remains in Retrofit's error body;
  endpoint-specific interpretation belongs to the consumer. No public API,
  model type or version change; the artifact stays 1.8.1.

## 1.8.1
- Every MyITMO request carries `Accept-Language` from
  `MyItmoConfiguration.getAcceptLanguage()` (default `ru`), so people search
  returns Cyrillic names instead of transliterations. An explicit header on a
  request wins.

## 1.8.0
- `api.bars`: BARS client with ITMO.ID login, SSO session login, external OIDC
  code exchange, silent renewal through `BarsCodeSupplier`, period selection,
  discipline and flow catalogs, student journal with marks and approvals.
- Javadoc links to Lombok getters fixed.

## 1.7.x
- Sport venue IDs documented as raw values; `building_id` nullable.
- Sport flow limits request; attendance nullability.

## 1.6.0
- Recordbook, control-event tree, sport semesters and scores as used by the
  ITMO.Widgets recordbook.
