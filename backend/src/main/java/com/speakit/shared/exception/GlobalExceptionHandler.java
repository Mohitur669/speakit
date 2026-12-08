package com.speakit.shared.exception;
import com.speakit.stt.exception.SttException;
import com.speakit.tts.exception.SpeechConversionException;
import org.springframework.security.authentication.BadCredentialsException;

import com.speakit.shared.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import io.sentry.Sentry;
import io.sentry.SentryLevel;
import io.sentry.protocol.Mechanism;
import io.sentry.exception.ExceptionMechanismException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private ApiErrorResponse buildResponse(HttpStatus status, String error, String message, HttpServletRequest request) {
        return ApiErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(error)
                .message(message)
                .path(request.getRequestURI())
                .build();
    }

    private void captureHandledException(Throwable ex, SentryLevel level) {
        Mechanism mechanism = new Mechanism();
        mechanism.setType("GlobalExceptionHandler");
        mechanism.setHandled(true);
        
        ExceptionMechanismException mechanismException = 
                new ExceptionMechanismException(mechanism, ex, Thread.currentThread());
        
        Sentry.withScope(scope -> {
            scope.setLevel(level);
            Sentry.captureException(mechanismException);
        });
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationExceptions(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Validation failed: {} errors — fields: {}", 
                ex.getBindingResult().getErrorCount(),
                ex.getBindingResult().getFieldErrors().stream()
                        .map(fe -> fe.getField() + "=" + fe.getRejectedValue() + " (" + fe.getDefaultMessage() + ")")
                        .toList());
        
        // Report handled exception to Sentry with handled: true and level: info
        captureHandledException(ex, SentryLevel.INFO);

        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        ApiErrorResponse response = buildResponse(HttpStatus.BAD_REQUEST, "Validation Error", "Invalid input data", request);
        response.setValidationErrors(errors);
        
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParams(
            org.springframework.web.bind.MissingServletRequestParameterException ex,
            HttpServletRequest request) {
        log.warn("Missing request parameter: {}", ex.getParameterName());
        captureHandledException(ex, SentryLevel.INFO);
        ApiErrorResponse response = buildResponse(
                HttpStatus.BAD_REQUEST,
                "Bad Request",
                "Required request parameter '" + ex.getParameterName() + "' is missing",
                request);
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex,
            HttpServletRequest request) {
        log.warn("Unsupported Media Type: {} for request URI: {}", ex.getContentType(), request.getRequestURI());
        captureHandledException(ex, SentryLevel.INFO);
        ApiErrorResponse response = buildResponse(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Unsupported Media Type",
                "Content-Type '" + ex.getContentType() + "' is not supported. Supported media types: " + ex.getSupportedMediaTypes(),
                request);
        return new ResponseEntity<>(response, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request) {
        log.warn("Method Not Allowed: {} for request URI: {}", ex.getMethod(), request.getRequestURI());
        captureHandledException(ex, SentryLevel.INFO);
        ApiErrorResponse response = buildResponse(
                HttpStatus.METHOD_NOT_ALLOWED,
                "Method Not Allowed",
                "HTTP method '" + ex.getMethod() + "' is not supported for this endpoint",
                request);
        return new ResponseEntity<>(response, HttpStatus.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleRateLimitExceeded(RateLimitExceededException ex, HttpServletRequest request) {
        log.warn("Rate limit exceeded for request. Retry after: {}s", ex.getRetryAfterSeconds());
        
        // Report handled exception to Sentry with handled: true and level: warning
        captureHandledException(ex, SentryLevel.WARNING);

        ApiErrorResponse response = buildResponse(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", "Rate limit exceeded. Please try again later.", request);
        
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
                .body(response);
    }

    @ExceptionHandler(SpeechConversionException.class)
    public ResponseEntity<ApiErrorResponse> handleSpeechConversion(SpeechConversionException ex, HttpServletRequest request) {
        log.error("TTS conversion failed: {}", ex.getMessage());
        
        // Report handled exception to Sentry with handled: true and level: error
        captureHandledException(ex, SentryLevel.ERROR);

        ApiErrorResponse response = buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "TTS_ERROR", "Speech synthesis failed. Please try a different voice or shorter text.", request);
        return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatusException(
            org.springframework.web.server.ResponseStatusException ex, HttpServletRequest request) {
        log.warn("Response status exception: {} - {}", ex.getStatusCode(), ex.getReason());
        captureHandledException(ex, SentryLevel.INFO);
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        ApiErrorResponse response = buildResponse(status, status.getReasonPhrase(), ex.getReason(), request);
        return new ResponseEntity<>(response, status);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleBadCredentials(BadCredentialsException ex, HttpServletRequest request) {
        log.warn("Authentication failed: {}", ex.getMessage());
        ApiErrorResponse response = buildResponse(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), request);
        return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler({
            BusinessException.class,
            SttException.class,
            IllegalArgumentException.class,
            IllegalStateException.class
    })
    public ResponseEntity<ApiErrorResponse> handleRuntimeException(RuntimeException ex, HttpServletRequest request) {
        log.warn("Business rule violation: {}", ex.getMessage());
        
        // Report handled exception to Sentry with handled: true and level: warning
        captureHandledException(ex, SentryLevel.WARNING);

        if (ex.getMessage() != null && ex.getMessage().startsWith("EMAIL_NOT_VERIFIED")) {
            String email = ex.getMessage().contains(":") ? ex.getMessage().split(":")[1] : "";
            ApiErrorResponse response = buildResponse(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", email, request);
            return new ResponseEntity<>(response, HttpStatus.FORBIDDEN);
        }
        ApiErrorResponse response = buildResponse(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), request);
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneralException(Exception ex, HttpServletRequest request) {
        log.error("Unexpected system error", ex);
        
        // Report handled exception to Sentry with handled: true and level: error
        captureHandledException(ex, SentryLevel.ERROR);

        ApiErrorResponse response = buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", "An unexpected error occurred.", request);
        return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
