package com.yuno.recovery.api

import com.yuno.recovery.application.DuplicateTransactionException
import com.yuno.recovery.application.RecommendationNotFoundException
import com.yuno.recovery.application.TransactionNotFoundException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.net.URI

@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(ex: MethodArgumentNotValidException): ResponseEntity<ProblemDetail> {
        val detail = ex.bindingResult.fieldErrors.joinToString("; ") { "${it.field}: ${it.defaultMessage}" }
        return problem(HttpStatus.BAD_REQUEST, "Validation failed", detail.ifBlank { ex.message })
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(ex: HttpMessageNotReadableException): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.BAD_REQUEST, "Malformed request", ex.mostSpecificCause.message ?: ex.message)

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun typeMismatch(ex: MethodArgumentTypeMismatchException): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.BAD_REQUEST, "Invalid parameter", "Parameter '${ex.name}' has an invalid value")

    @ExceptionHandler(IllegalArgumentException::class)
    fun illegalArgument(ex: IllegalArgumentException): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.BAD_REQUEST, "Invalid request", ex.message)

    @ExceptionHandler(DuplicateTransactionException::class)
    fun duplicate(ex: DuplicateTransactionException): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.CONFLICT, "Duplicate transaction", ex.message)

    @ExceptionHandler(TransactionNotFoundException::class, RecommendationNotFoundException::class)
    fun notFound(ex: RuntimeException): ResponseEntity<ProblemDetail> =
        problem(HttpStatus.NOT_FOUND, "Not found", ex.message)

    private fun problem(status: HttpStatus, title: String, detail: String?): ResponseEntity<ProblemDetail> {
        val body = ProblemDetail.forStatusAndDetail(status, detail ?: title).apply {
            this.title = title
            type = URI.create("about:blank")
        }
        return ResponseEntity.status(status).body(body)
    }
}
