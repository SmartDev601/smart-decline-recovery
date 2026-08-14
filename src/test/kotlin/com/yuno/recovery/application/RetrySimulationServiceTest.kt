package com.yuno.recovery.application

import com.yuno.recovery.domain.DeclineClassification
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals

class RetrySimulationServiceTest {

    @Test
    fun `assumed success rates sit inside the 15-40 percent industry band on average`() {
        assertEquals(BigDecimal("0.35"), RetrySimulationService.successRate(DeclineClassification.SOFT_HIGH))
        assertEquals(BigDecimal("0.22"), RetrySimulationService.successRate(DeclineClassification.SOFT_MEDIUM))
        assertEquals(BigDecimal("0.10"), RetrySimulationService.successRate(DeclineClassification.SOFT_LOW))
        assertEquals(BigDecimal.ZERO, RetrySimulationService.successRate(DeclineClassification.HARD))
    }

    @Test
    fun `authorization rate helper uses four decimal places`() {
        assertEquals(BigDecimal("0.7900"), AcquirerRankingService.rate(79, 100))
        assertEquals(BigDecimal("0.0000"), AcquirerRankingService.rate(0, 0))
    }
}
