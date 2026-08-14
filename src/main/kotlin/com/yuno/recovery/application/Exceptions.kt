package com.yuno.recovery.application

class DuplicateTransactionException(val idempotencyKey: String) :
    RuntimeException("Transaction with idempotency key '$idempotencyKey' already exists")

class TransactionNotFoundException(val transactionId: String) :
    RuntimeException("Transaction '$transactionId' was not found")

class RecommendationNotFoundException(val transactionId: String) :
    RuntimeException("No retry recommendation found for transaction '$transactionId'")
