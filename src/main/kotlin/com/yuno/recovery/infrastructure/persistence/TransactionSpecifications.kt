package com.yuno.recovery.infrastructure.persistence

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.TransactionStatus
import org.springframework.data.jpa.domain.Specification

object TransactionSpecifications {
    fun withFilters(
        country: Country?,
        acquirer: Acquirer?,
        status: TransactionStatus?,
        declineCode: DeclineCode?,
    ): Specification<TransactionEntity> =
        Specification { root, _, cb ->
            val predicates = buildList {
                if (country != null) add(cb.equal(root.get<Country>("country"), country))
                if (acquirer != null) add(cb.equal(root.get<Acquirer>("acquirer"), acquirer))
                if (status != null) add(cb.equal(root.get<TransactionStatus>("status"), status))
                if (declineCode != null) add(cb.equal(root.get<DeclineCode>("declineCode"), declineCode))
            }
            if (predicates.isEmpty()) {
                cb.conjunction()
            } else {
                cb.and(*predicates.toTypedArray())
            }
        }
}
