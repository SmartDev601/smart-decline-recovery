package com.yuno.recovery.domain

enum class Country {
    BR,
    MX,
    CO,
}

enum class Acquirer {
    ACQUIRER_A,
    ACQUIRER_B,
    ACQUIRER_C,
}

enum class PaymentMethod {
    CREDIT,
    DEBIT,
}

enum class TransactionStatus {
    APPROVED,
    DECLINED,
}

enum class DeclineCode {
    STOLEN_CARD,
    LOST_CARD,
    CLOSED_ACCOUNT,
    INVALID_CARD,
    SUSPECTED_FRAUD,
    EXPIRED_CARD,
    ISSUER_TIMEOUT,
    ISSUER_UNAVAILABLE,
    SYSTEM_MALFUNCTION,
    INSUFFICIENT_FUNDS,
    DO_NOT_HONOR,
    VELOCITY_EXCEEDED,
    EXCEEDS_WITHDRAWAL_LIMIT,
    REFER_TO_ISSUER,
    RESTRICTED_CARD,
}

enum class DeclineClassification {
    HARD,
    SOFT_HIGH,
    SOFT_MEDIUM,
    SOFT_LOW,
}

enum class RetryTiming {
    IMMEDIATE,
    ONE_HOUR,
    SIX_HOURS,
    TWENTY_FOUR_HOURS,
    DO_NOT_RETRY,
}

enum class RetryRouting {
    SAME_ACQUIRER,
    ALTERNATE_ACQUIRER,
    NONE,
}

enum class RetryPriority {
    HIGH,
    MEDIUM,
    LOW,
    NONE,
}
