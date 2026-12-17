package dev.alllexey.itmoapi.myitmo.finances

import dev.alllexey.itmoapi.core.*
import dev.alllexey.itmoapi.testing.mockExchange
import dev.alllexey.itmoapi.testing.fixture
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.*
import kotlin.time.Instant

class FinancesApiTest {
    @Test
    fun inclusiveDateBoundsAreZeroPaddedIndependentlyAndCategoryWhitespaceIsUnmodified() = runTest {
        for ((from, to) in listOf(null to null, LocalDate(2026, 1, 5) to null,
            null to LocalDate(2026, 1, 9), LocalDate(2026, 1, 5) to LocalDate(2026, 1, 9))) {
            val query = buildMap {
                if (from != null) put("dateFrom", listOf("2026-01-05"))
                if (to != null) put("dateTo", listOf("2026-01-09"))
            }
            val total = mockExchange("/api/finances/scholarship/total", fixture("finances/totals.json"), query) {
                FinancesApiImpl(it).getScholarshipTotals(from, to)
            }.single()
            assertEquals(ScholarshipTotal(901, " \nSynthetic scholarship\n ", 12345), total)
        }
    }

    @Test
    fun emptyTotalsAndHttp400Api100ArePreserved() = runTest {
        assertTrue(mockExchange("/api/finances/scholarship/total", fixture("finances/empty.json")) {
            FinancesApiImpl(it).getScholarshipTotals()
        }.isEmpty())
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/finances/scholarship/total", fixture("finances/error.json"), status = 400) {
                FinancesApiImpl(it).getScholarshipTotals()
            }
        }
        assertEquals(400, failure.status)
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun payoutsKeepEachDateWithCreditedAmountsAndTheirBreakdown() = runTest {
        val payouts = mockExchange("/api/finances/scholarship/income", fixture("finances/payouts.json")) {
            FinancesApiImpl(it).getScholarshipPayouts()
        }
        assertEquals(listOf(LocalDate(2026, 11, 25), LocalDate(2026, 10, 26)), payouts.map { it.paymentDate })
        val first = payouts.first().payment
        assertEquals(
            listOf(ScholarshipPayoutItem(9001, "Синтетическая выплата", 4321.5, "40817*********0000", "Синтетический комментарий")),
            first.income,
        )
        assertEquals(
            listOf(
                ScholarshipPayoutItem(9101, "Синтетическая академическая стипендия", 3000.0, null, null),
                ScholarshipPayoutItem(9102, "Синтетическая надбавка", 1321.5, null, null),
            ),
            first.incomeDetails,
        )
        assertEquals(3000.0, payouts[1].payment.income.single().sum)
        assertNull(payouts[1].payment.income.single().comment)
        assertTrue(payouts[1].payment.incomeDetails.isEmpty())
    }

    @Test
    fun payoutsWithoutOptionalFieldsUseEmptyDefaultsAndDatesFollowMoscow() = runTest {
        val payouts = mockExchange("/api/finances/scholarship/income", fixture("finances/payouts-absence.json")) {
            FinancesApiImpl(it).getScholarshipPayouts()
        }
        assertEquals(
            ScholarshipPayout(
                LocalDate(2026, 9, 25),
                ScholarshipPayment(income = listOf(ScholarshipPayoutItem(9001, "Синтетическая выплата", 100.0))),
            ),
            payouts[0],
        )
        // 21:00 UTC is midnight of the next day in Moscow.
        assertEquals(ScholarshipPayout(LocalDate(2026, 8, 25), ScholarshipPayment()), payouts[1])
    }

    @Test
    fun emptyPayoutsAndHttp400Api100ArePreserved() = runTest {
        assertTrue(mockExchange("/api/finances/scholarship/income", fixture("finances/empty.json")) {
            FinancesApiImpl(it).getScholarshipPayouts()
        }.isEmpty())
        val failure = assertFailsWith<MyItmoException.Api> {
            mockExchange("/api/finances/scholarship/income", fixture("finances/error.json"), status = 400) {
                FinancesApiImpl(it).getScholarshipPayouts()
            }
        }
        assertEquals(100, failure.errorCode)
    }

    @Test
    fun payoutItemToStringHidesTheMaskedAccount() {
        val item = ScholarshipPayoutItem(9001, "Синтетическая выплата", 1.0, "40817*********0000", null)
        assertFalse("40817" in item.toString())
        assertTrue("[redacted]" in item.toString())
    }

    @Test
    fun assignmentsKeepSumAndPaymentPeriods() = runTest {
        val assignment = mockExchange("/api/finances/scholarship/account", fixture("finances/assignments.json")) {
            FinancesApiImpl(it).getScholarshipAssignments()
        }.single()
        assertEquals(
            ScholarshipAssignment(
                sum = 3000.0,
                paymentItems = listOf(
                    ScholarshipAssignmentPeriod(LocalDate(2026, 9, 1), LocalDate(2027, 1, 31)),
                    ScholarshipAssignmentPeriod(LocalDate(2027, 2, 1), null),
                ),
            ),
            assignment,
        )
    }

    @Test
    fun assignmentsAreReadTolerantly() = runTest {
        val assignments = mockExchange("/api/finances/scholarship/account", fixture("finances/assignments-tolerant.json")) {
            FinancesApiImpl(it).getScholarshipAssignments()
        }
        assertEquals(
            listOf(
                ScholarshipAssignment(),
                ScholarshipAssignment(),
                ScholarshipAssignment(1500.25, listOf(ScholarshipAssignmentPeriod(), ScholarshipAssignmentPeriod())),
            ),
            assignments,
        )
    }

    @Test
    fun emptyNullOrNonArrayAssignmentsAreEmpty() = runTest {
        for (name in listOf("empty", "null-result", "assignments-object")) {
            val assignments = mockExchange("/api/finances/scholarship/account", fixture("finances/$name.json")) {
                FinancesApiImpl(it).getScholarshipAssignments()
            }
            assertTrue(assignments.isEmpty(), name)
        }
    }

    @Test
    fun tuitionAvailabilityIsAPlainBooleanAndFalseForStateFundedStudents() = runTest {
        for ((name, expected) in listOf("tuition-available" to true, "tuition-unavailable" to false)) {
            val available: Boolean = mockExchange("/api/finances/edupayments/availability", fixture("finances/$name.json")) {
                FinancesApiImpl(it).getTuitionAvailability()
            }
            assertEquals(expected, available)
        }
    }

    @Test
    fun tuitionContractsKeepNumberYearProgramAndPaymentSize() = runTest {
        val contract = mockExchange("/api/finances/edupayments/contracts", fixture("finances/tuition-contracts.json")) {
            FinancesApiImpl(it).getTuitionContracts()
        }.single()
        assertEquals(
            TuitionContract(
                contractId = "00-00000002",
                number = "T-0000-0002",
                dateStart = Instant.parse("2026-08-31T21:00:00Z"),
                dateEnd = Instant.parse("2027-08-30T21:00:00Z"),
                active = true,
                program = "Синтетическая образовательная программа",
                period = "семестр",
                sum = 100000.5,
            ),
            contract,
        )
    }

    @Test
    fun stateFundedStudentsGetEmptyOrNullTuitionContracts() = runTest {
        for (name in listOf("empty", "null-result")) {
            val contracts = mockExchange("/api/finances/edupayments/contracts", fixture("finances/$name.json")) {
                FinancesApiImpl(it).getTuitionContracts()
            }
            assertTrue(contracts.isEmpty())
        }
    }

    @Test
    fun tuitionPaymentsKeepEachAgreementsBalanceAndSchedule() = runTest {
        val contract = mockExchange("/api/finances/edupayments/payments", fixture("finances/tuition-payments.json")) {
            FinancesApiImpl(it).getTuitionPayments()
        }.single()
        assertEquals("00-00000002", contract.contractId)
        assertEquals("T-0000-0002", contract.number)
        assertEquals("Синтетический договор об обучении", contract.name)
        assertEquals(Instant.parse("2026-08-31T21:00:00Z"), contract.dateStart)
        assertEquals(Instant.parse("2027-08-30T21:00:00Z"), contract.dateEnd)
        assertTrue(contract.active)
        assertEquals(0.0, contract.balance)
        assertEquals(
            listOf(
                TuitionPayment(100000.5, 100000.5, Instant.parse("2026-09-14T21:00:00Z"), "1 семестр"),
                TuitionPayment(100000.0, 0.0, Instant.parse("2027-02-14T21:00:00Z"), "2 семестр"),
            ),
            contract.payments,
        )
    }

    @Test
    fun stateFundedStudentsGetEmptyOrNullTuitionPayments() = runTest {
        for (name in listOf("empty", "null-result")) {
            val payments = mockExchange("/api/finances/edupayments/payments", fixture("finances/$name.json")) {
                FinancesApiImpl(it).getTuitionPayments()
            }
            assertTrue(payments.isEmpty())
        }
    }
}
