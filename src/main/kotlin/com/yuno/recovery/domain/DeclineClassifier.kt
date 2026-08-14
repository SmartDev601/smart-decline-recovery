package com.yuno.recovery.domain

class DeclineClassifier(
    private val catalog: DeclineCodeCatalog = DeclineCodeCatalog,
) {
    fun classify(transaction: PaymentTransaction): DeclineClassification? {
        if (transaction.status != TransactionStatus.DECLINED) {
            return null
        }
        return catalog.classify(transaction.declineCode)
    }

    fun isSoft(code: DeclineCode?): Boolean = catalog.policyFor(code).isSoft
}
