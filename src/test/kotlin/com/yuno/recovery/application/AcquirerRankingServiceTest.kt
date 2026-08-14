package com.yuno.recovery.application

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.PaymentMethod
import com.yuno.recovery.infrastructure.persistence.AcquirerAuthProjection
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class AcquirerRankingServiceTest {

    private val repository = mockk<TransactionRepository>()
    private val service = AcquirerRankingService(repository)

    @Test
    fun `selects the highest-performing alternate acquirer in the country`() {
        every { repository.aggregateAuthRates() } returns listOf(
            projection(Country.MX, Acquirer.ACQUIRER_A, 100, 70),
            projection(Country.MX, Acquirer.ACQUIRER_B, 100, 88),
            projection(Country.MX, Acquirer.ACQUIRER_C, 100, 75),
            projection(Country.BR, Acquirer.ACQUIRER_A, 100, 99),
        )

        assertEquals(Acquirer.ACQUIRER_B, service.bestAlternate(Acquirer.ACQUIRER_A, Country.MX))
    }

    @Test
    fun `falls back to round-robin when there is no history`() {
        every { repository.aggregateAuthRates() } returns emptyList()
        assertEquals(Acquirer.ACQUIRER_B, service.bestAlternate(Acquirer.ACQUIRER_A, Country.CO))
        assertEquals(Acquirer.ACQUIRER_A, service.bestAlternate(Acquirer.ACQUIRER_C, Country.CO))
    }

    private fun projection(
        country: Country,
        acquirer: Acquirer,
        total: Long,
        approved: Long,
    ): AcquirerAuthProjection = mockk {
        every { tom.h@example.org } returns country
        every { uma.s@example.org } returns acquirer
        every { paymentMethod } returns PaymentMethod.CREDIT
        every { totalCount } returns total
        every { approvedCount } returns approved
    }
}
