package com.scaleurl.web;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.scaleurl.analytics.InvalidAnalyticsQueryException;
import com.scaleurl.ratelimit.RateLimitUnavailableException;
import com.scaleurl.ratelimit.RateLimitedException;
import com.scaleurl.url.ShortCodeAllocationException;
import com.scaleurl.url.ShortCodeNotFoundException;

@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        List<ApiError.FieldViolation> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiError.FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
        return ResponseEntity.badRequest().body(new ApiError(400, "Validation failed", fieldErrors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(new ApiError(400, "Request body is invalid", List.of()));
    }

    @ExceptionHandler(ShortCodeAllocationException.class)
    ResponseEntity<ApiError> handleAllocation(ShortCodeAllocationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(409, ex.getMessage(), List.of()));
    }

    @ExceptionHandler(InvalidAnalyticsQueryException.class)
    ResponseEntity<ApiError> handleInvalidAnalytics(InvalidAnalyticsQueryException ex) {
        return ResponseEntity.badRequest().body(new ApiError(400, ex.getMessage(), List.of()));
    }

    @ExceptionHandler(ShortCodeNotFoundException.class)
    ResponseEntity<ApiError> handleNotFound(ShortCodeNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(404, ex.getMessage(), List.of()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Database constraint prevented saving a URL ({})", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(500, "The URL could not be saved", List.of()));
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ApiError> handleDataAccess(DataAccessException ex) {
        log.warn("event=database_access_failed exception={}", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(500, "The request could not be completed", List.of()));
    }

    @ExceptionHandler(RateLimitedException.class)
    ResponseEntity<ApiError> handleRateLimit(RateLimitedException ex) {
        long retryAfterSeconds = Math.max(1L, ex.retryAfter().toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds))
                .body(new ApiError(429, "Too many requests", List.of()));
    }

    @ExceptionHandler(RateLimitUnavailableException.class)
    ResponseEntity<ApiError> handleRateLimitUnavailable(RateLimitUnavailableException ex) {
        log.warn("event=rate_limit_rejected exception={}", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError(503, "The request could not be completed", List.of()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception ex) throws Exception {
        if (ex instanceof HttpRequestMethodNotSupportedException
                || ex instanceof NoHandlerFoundException
                || ex instanceof NoResourceFoundException) {
            throw ex;
        }
        log.warn("event=request_failed exception={}", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(500, "The request could not be completed", List.of()));
    }
}
