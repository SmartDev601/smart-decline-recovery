package com.yuno.recovery.application

import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.RetryOrchestrator
import com.yuno.recovery.domain.RoundRobinAlternateSelector
import com.yuno.recovery.domain.TransactionFixtures
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.util.UUID
import kotlin.test.assertEquals

class MetricsCalculatorTest {

    private val orchestrator = RetryOrchestrator(alternateSelector = RoundRobinAlternateSelector)

    @Test
    fun `computes auth rate soft-decline rate and recovery volume`() {
        val approved = (1..8).map { i ->
            TransactionFixtures.approved(
                amount = "100.00",
                id = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-${i.toString().padStart(12, '0')}"),
            )
        }
        val soft = TransactionFixtures.declined(
            DeclineCode.INSUFFICIENT_FUNDS,
            amount = "250.00",
            id = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"),
        )
        val hard = TransactionFixtures.declined(
            DeclineCode.STOLEN_CARD,
            amount = "400.00",
            id = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"),
        )
        val transactions = approved + soft + hard
        val recommendations = listOf(soft, hard).map { orchestrator.recommend(it) }

        val metrics = MetricsCalculator.calculate(transactions, recommendations)

        assertEquals(10, metrics.totalAttempts)
        assertEquals(8, metrics.approved)
        assertEquals(2, metrics.declined)
        assertEquals(BigDecimal("0.8000"), metrics.authorizationRate)
        assertEquals(1, metrics.softDeclines)
        assertEquals(1, metrics.hardDeclines)
        assertEquals(BigDecimal("0.5000"), metrics.softDeclineRate)
        assertEquals(1, metrics.potentialRecoveryCount)
        assertEquals(BigDecimal("250.00"), metrics.potentialRecoveryVolumeUsd)
        assertEquals(DeclineClassification.SOFT_MEDIUM, recommendations[0].classification)
    }
}
