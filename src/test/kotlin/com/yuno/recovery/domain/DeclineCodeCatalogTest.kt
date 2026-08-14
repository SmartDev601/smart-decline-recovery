package com.yuno.recovery.domain

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeclineCodeCatalogTest {

    @ParameterizedTest
    @CsvSource(
        "STOLEN_CARD, HARD",
        "LOST_CARD, HARD",
        "CLOSED_ACCOUNT, HARD",
        "INVALID_CARD, HARD",
        "SUSPECTED_FRAUD, HARD",
        "EXPIRED_CARD, HARD",
        "ISSUER_TIMEOUT, SOFT_HIGH",
        "ISSUER_UNAVAILABLE, SOFT_HIGH",
        "SYSTEM_MALFUNCTION, SOFT_HIGH",
        "INSUFFICIENT_FUNDS, SOFT_MEDIUM",
        "DO_NOT_HONOR, SOFT_MEDIUM",
        "VELOCITY_EXCEEDED, SOFT_MEDIUM",
        "EXCEEDS_WITHDRAWAL_LIMIT, SOFT_MEDIUM",
        "REFER_TO_ISSUER, SOFT_LOW",
        "RESTRICTED_CARD, SOFT_LOW",
    )
    fun `classifies every catalogued decline code`(code: DeclineCode, expected: DeclineClassification) {
        assertEquals(expected, DeclineCodeCatalog.classify(code))
    }

    @Test
    fun `unknown or missing codes default to hard decline`() {
        val policy = DeclineCodeCatalog.policyFor(null)
        assertEquals(DeclineClassification.HARD, policy.classification)
        assertFalse(policy.isSoft)
        assertEquals(RetryTiming.DO_NOT_RETRY, policy.timing)
    }

    @Test
    fun `catalog covers at least twelve distinct codes`() {
        assertTrue(DeclineCodeCatalog.allPolicies().size >= 12)
        assertEquals(DeclineCode.entries.size, DeclineCodeCatalog.allPolicies().size)
    }

    @Test
    fun `classifier returns null for approved transactions`() {
        val classifier = DeclineClassifier()
        assertEquals(null, classifier.classify(TransactionFixtures.approved()))
        assertEquals(
            DeclineClassification.SOFT_HIGH,
            classifier.classify(TransactionFixtures.declined(DeclineCode.ISSUER_TIMEOUT)),
        )
    }
}
