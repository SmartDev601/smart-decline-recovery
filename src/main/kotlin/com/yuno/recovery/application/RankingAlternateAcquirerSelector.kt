package com.yuno.recovery.application

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.AlternateAcquirerSelector
import com.yuno.recovery.domain.Country
import org.springframework.stereotype.Component

@Component
class RankingAlternateAcquirerSelector(
    private val acquirerRankingService: AcquirerRankingService,
) : AlternateAcquirerSelector {
    override fun select(current: Acquirer, country: Country): Acquirer =
        acquirerRankingService.bestAlternate(current, country)
}
