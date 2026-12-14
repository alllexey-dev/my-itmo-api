package dev.alllexey.itmoapi.myitmo.sport

import dev.alllexey.itmoapi.core.MyItmoException
import dev.alllexey.itmoapi.testing.fixture
import dev.alllexey.itmoapi.testing.mockExchange
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.*

class SportSignResultTest {
    private suspend fun signIn(response: String, status: Int = 200, failure: IOException? = null): SportSignResult =
        mockExchange(
            "/api/sport/sign/schedule/lessons", response, method = HttpMethod.Post, body = "[500001]", status = status,
            inspect = { if (failure != null) throw failure },
        ) { SportApiImpl(it).signInLesson(500001) }

    @Test
    fun enrolledLessonIsBooked() = runTest {
        assertSame(SportSignResult.Booked, signIn(fixture("sport/lessons.json")))
    }

    private fun refusal(reasons: String) =
        """{"error_code":137,"error_message":"нельзя записать студента: $reasons","result":null}"""

    @Test
    fun capacityAsTheOnlyReasonIsFull() = runTest {
        val legacyContext = refusal("нет свободных мест на занятии (student 100001, lesson 500001)")
        for (status in listOf(400, 200)) {
            assertSame(SportSignResult.Full, signIn(fixture("sport/sign-in-full.json"), status))
            assertSame(SportSignResult.Full, signIn(legacyContext, status))
        }
    }

    @Test
    fun anotherReasonIsRejectedWithOrWithoutCapacity() = runTest {
        val responses = listOf(
            fixture("sport/sign-in-error.json"),
            refusal("Занятие в прошлом"),
            refusal("Выбрано 2 занятия на неделе: 2026-01-12, нет свободных мест на занятии"),
            refusal("нет свободных мест на занятии, Выбрано 1 занятие в этот день"),
            """{"error_code":137,"error_message":null,"result":null}""",
        )
        for (response in responses) {
            for (status in listOf(400, 200)) {
                val rejected = assertIs<SportSignResult.Rejected>(signIn(response, status))
                assertEquals(137, rejected.refusal.errorCode)
                assertEquals(status, rejected.refusal.status)
            }
        }
        val reasons = assertIs<SportSignResult.Rejected>(signIn(fixture("sport/sign-in-error.json"), 400)).refusal.serverMessage
        assertEquals(
            "нельзя записать студента: Выбрано 1 занятие в этот день, Есть запись на занятия в это время: Синтетика в 2026-01-15",
            reasons,
        )
    }

    @Test
    fun noDecisionAboutTheLessonIsRetriedLater() = runTest {
        val missingResult = """{"error_code":0,"error_message":null,"result":null}"""
        val sessionCode = """{"error_code":401,"error_message":"synthetic","result":null}"""
        val notJwt = """{"error_code":94,"error_message":"synthetic","result":null}"""
        val serverError = """{"error_code":1,"error_message":"synthetic","result":null}"""
        val cases = listOf(
            Triple(notJwt, 400, MyItmoException.Api::class),
            Triple(serverError, 500, MyItmoException.Api::class),
            Triple(fixture("sport/sign-in-full.json"), 500, MyItmoException.Api::class),
            Triple(sessionCode, 200, MyItmoException.Api::class),
            Triple("<html>Bad Gateway</html>", 502, MyItmoException.Http::class),
            Triple("{}", 401, MyItmoException.Auth::class),
            Triple(missingResult, 200, MyItmoException.Empty::class),
        )
        for ((response, status, cause) in cases) {
            val retry = assertIs<SportSignResult.RetryLater>(signIn(response, status))
            assertTrue(cause.isInstance(retry.cause), "Unexpected cause for status $status")
        }
        val offline = assertIs<SportSignResult.RetryLater>(signIn("{}", failure = IOException("Synthetic engine failure")))
        assertIs<MyItmoException.Network>(offline.cause)
    }
}
