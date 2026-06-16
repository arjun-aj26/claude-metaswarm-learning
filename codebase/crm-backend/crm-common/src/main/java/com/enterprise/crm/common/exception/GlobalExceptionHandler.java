package com.enterprise.crm.common.exception;

import com.enterprise.crm.common.dto.ErrorResponse;
import com.enterprise.crm.common.dto.ViolationDto;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(CrmNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(CrmNotFoundException ex) {
        log.debug("Resource not found: {}", ex.getUserMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(ex.getErrorCode(), ex.getUserMessage(), traceId()));
    }

    @ExceptionHandler(CrmValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(CrmValidationException ex) {
        log.debug("Validation failed: {}", ex.getUserMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withViolations(ex.getErrorCode(), ex.getUserMessage(),
                        ex.getViolations(), traceId()));
    }

    @ExceptionHandler(CrmAuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(CrmAuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of(ex.getErrorCode(), ex.getUserMessage(), traceId()));
    }

    @ExceptionHandler(CrmAuthorizationException.class)
    public ResponseEntity<ErrorResponse> handleAuthorization(CrmAuthorizationException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of(ex.getErrorCode(), ex.getUserMessage(), traceId()));
    }

    @ExceptionHandler(CrmConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(CrmConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(ex.getErrorCode(), ex.getUserMessage(), traceId()));
    }

    @ExceptionHandler(CrmBusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(CrmBusinessException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ErrorResponse.of(ex.getErrorCode(), ex.getUserMessage(), traceId()));
    }

    @ExceptionHandler(CrmRateLimitException.class)
    public ResponseEntity<ErrorResponse> handleRateLimit(CrmRateLimitException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
                .body(ErrorResponse.of(ex.getErrorCode(), ex.getUserMessage(), traceId()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBeanValidation(MethodArgumentNotValidException ex) {
        List<ViolationDto> violations = ex.getBindingResult().getAllErrors().stream()
                .map(error -> {
                    String field   = error instanceof FieldError fe ? fe.getField() : error.getObjectName();
                    String code    = error.getCode();
                    String message = error.getDefaultMessage();
                    return new ViolationDto(field, code, message);
                })
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withViolations(ErrorCodes.COMMON_VALIDATION_FAILED,
                        "Request validation failed", violations, traceId()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(ErrorCodes.COMMON_BAD_REQUEST,
                        "Malformed or unreadable request body", traceId()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withField(ErrorCodes.COMMON_BAD_REQUEST,
                        "Invalid parameter type for: " + ex.getName(),
                        ex.getName(), traceId()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of(ErrorCodes.COMMON_ACCESS_DENIED, "Access denied", traceId()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleSpringAuth(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of(ErrorCodes.COMMON_UNAUTHORIZED, "Authentication required", traceId()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of(ErrorCodes.COMMON_INTERNAL_ERROR,
                        "An unexpected error occurred", traceId()));
    }

    private String traceId() {
        String traceId = MDC.get("traceId");
        return traceId != null ? traceId : "unknown";
    }
}
