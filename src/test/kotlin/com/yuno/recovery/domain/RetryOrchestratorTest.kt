package com.yuno.recovery.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RetryOrchestratorTest {

    private val orchestrator = RetryOrchestrator(alternateSelector = RoundRobinAlternateSelector)

    @Test
    fun `hard decline is never retried`() {
        val rec = orchestrator.recommend(TransactionFixtures.declined(DeclineCode.STOLEN_CARD))
        assertFalse(rec.shouldRetry)
        assertEquals(RetryTiming.DO_NOT_RETRY, rec.timing)
        assertEquals(RetryRouting.NONE, rec.routing)
        assertNull(rec.recommendedAcquirer)
        assertEquals(DeclineClassification.HARD, rec.classification)
    }

    @Test
    fun `issuer timeout retries immediately on the next acquirer`() {
        val rec = orchestrator.recommend(
            TransactionFixtures.declined(DeclineCode.ISSUER_TIMEOUT, acquirer = Acquirer.ACQUIRER_A),
        )
        assertTrue(rec.shouldRetry)
        assertEquals(RetryTiming.IMMEDIATE, rec.timing)
        assertEquals(RetryRouting.ALTERNATE_ACQUIRER, rec.routing)
        assertEquals(Acquirer.ACQUIRER_B, rec.recommendedAcquirer)
        assertEquals(RetryPriority.HIGH, rec.priority)
        assertEquals(3, rec.maxAttempts)
        assertEquals(TransactionFixtures.declined(DeclineCode.ISSUER_TIMEOUT).occurredAt, rec.scheduledAt)
    }

    @Test
    fun `issuer unavailable waits one hour and switches acquirer`() {
        val tx = TransactionFixtures.declined(DeclineCode.ISSUER_UNAVAILABLE, acquirer = Acquirer.ACQUIRER_C)
        val rec = orchestrator.recommend(tx)
        assertEquals(RetryTiming.ONE_HOUR, rec.timing)
        assertEquals(Acquirer.ACQUIRER_A, rec.recommendedAcquirer)
        assertEquals(tx.occurredAt.plusSeconds(3600), rec.scheduledAt)
    }

    @Test
    fun `insufficient funds waits six hours on the same acquirer`() {
        val rec = orchestrator.recommend(
            TransactionFixtures.declined(DeclineCode.INSUFFICIENT_FUNDS, acquirer = Acquirer.ACQUIRER_B),
        )
        assertEquals(RetryTiming.SIX_HOURS, rec.timing)
        assertEquals(RetryRouting.SAME_ACQUIRER, rec.routing)
        assertEquals(Acquirer.ACQUIRER_B, rec.recommendedAcquirer)
        assertEquals(2, rec.maxAttempts)
        assertEquals(RetryPriority.MEDIUM, rec.priority)
    }

    @Test
    fun `do not honor and velocity exceeded use different strategies`() {
        val honor = orchestrator.recommend(TransactionFixtures.declined(DeclineCode.DO_NOT_HONOR))
        val velocity = orchestrator.recommend(TransactionFixtures.declined(DeclineCode.VELOCITY_EXCEEDED))
        assertEquals(RetryTiming.ONE_HOUR, honor.timing)
        assertEquals(RetryRouting.ALTERNATE_ACQUIRER, honor.routing)
        assertEquals(RetryTiming.TWENTY_FOUR_HOURS, velocity.timing)
        assertEquals(RetryRouting.SAME_ACQUIRER, velocity.routing)
        assertNotEquals(honor.timing, velocity.timing)
    }

    @Test
    fun `refer to issuer is optional low-priority with a single attempt`() {
        val rec = orchestrator.recommend(TransactionFixtures.declined(DeclineCode.REFER_TO_ISSUER))
        assertTrue(rec.shouldRetry)
        assertEquals(RetryPriority.LOW, rec.priority)
        assertEquals(1, rec.maxAttempts)
        assertEquals(RetryTiming.TWENTY_FOUR_HOURS, rec.timing)
    }

    @Test
    fun `retry limit is enforced`() {
        val rec = orchestrator.recommend(
            TransactionFixtures.declined(DeclineCode.INSUFFICIENT_FUNDS, retryAttempt = 2),
        )
        assertFalse(rec.shouldRetry)
        assertTrue(rec.retryLimitExceeded)
        assertEquals(RetryTiming.DO_NOT_RETRY, rec.timing)
        assertEquals(2, rec.maxAttempts)
    }

    @Test
    fun `approved transactions are not retried`() {
        val rec = orchestrator.recommend(TransactionFixtures.approved())
        assertFalse(rec.shouldRetry)
        assertEquals(RetryTiming.DO_NOT_RETRY, rec.timing)
    }

    @Test
    fun `recommendations are deterministic`() {
        val tx = TransactionFixtures.declined(DeclineCode.SYSTEM_MALFUNCTION, acquirer = Acquirer.ACQUIRER_B)
        assertEquals(orchestrator.recommend(tx), orchestrator.recommend(tx))
    }

    @Test
    fun `restricted card stays on the same acquirer`() {
        val rec = orchestrator.recommend(
            TransactionFixtures.declined(DeclineCode.RESTRICTED_CARD, acquirer = Acquirer.ACQUIRER_C),
        )
        assertEquals(RetryRouting.SAME_ACQUIRER, rec.routing)
        assertEquals(Acquirer.ACQUIRER_C, rec.recommendedAcquirer)
        assertEquals(1, rec.maxAttempts)
    }
}
