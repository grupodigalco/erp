package com.digalco.erp.shared.infrastructure.http;

import com.digalco.erp.shared.domain.exception.ConflictException;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.exception.MissingReferenceException;
import com.digalco.erp.shared.domain.exception.NotFoundException;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// The single HTTP edge of the bridge: every expected failure of the domain and every failure of
// the transport leaves through here, and every response is the canonical ErrorResponse.
// There is deliberately no handler for the generic Exception: an unexpected error stays a server
// error and an unknown route stays a 404.
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String VALIDATION = "validation";

    private static final String TECHNICAL_ERROR = "technical_error";

    private static final String UNREADABLE_BODY = "Request body is missing or malformed";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleInvalidArgument(MethodArgumentNotValidException ex,
                                                               HttpServletRequest request) {
        String message = fieldErrors(ex);
        logClientError(request, VALIDATION);
        return response(HttpStatus.BAD_REQUEST, VALIDATION, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        logClientError(request, VALIDATION);
        return response(HttpStatus.BAD_REQUEST, VALIDATION, UNREADABLE_BODY);
    }

    @ExceptionHandler(MalformedPayloadException.class)
    public ResponseEntity<ErrorResponse> handleMalformedPayload(MalformedPayloadException ex,
                                                                 HttpServletRequest request) {
        logClientError(request, VALIDATION);
        return response(HttpStatus.BAD_REQUEST, VALIDATION, ex.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex, HttpServletRequest request) {
        logClientError(request, ex.errorCode());
        return response(HttpStatus.NOT_FOUND, ex.errorCode(), ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex, HttpServletRequest request) {
        logClientError(request, ex.errorCode());
        return response(HttpStatus.CONFLICT, ex.errorCode(), ex.getMessage());
    }

    @ExceptionHandler(MissingReferenceException.class)
    public ResponseEntity<ErrorResponse> handleMissingReference(MissingReferenceException ex,
                                                                  HttpServletRequest request) {
        logClientError(request, ex.errorCode());
        return response(HttpStatus.UNPROCESSABLE_CONTENT, ex.errorCode(), ex.getMessage());
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponse> handleDomainException(DomainException ex, HttpServletRequest request) {
        logClientError(request, VALIDATION);
        return response(HttpStatus.UNPROCESSABLE_CONTENT, VALIDATION, ex.getMessage());
    }

    @ExceptionHandler(TechnicalFailureException.class)
    public ResponseEntity<ErrorResponse> handleTechnicalFailure(TechnicalFailureException ex,
                                                                 HttpServletRequest request) {
        log.error("httpTechnicalFailure method={} path={} cause={}",
                request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);
        return response(HttpStatus.SERVICE_UNAVAILABLE, TECHNICAL_ERROR, ex.getMessage());
    }

    // The message names every offending field with its validation detail, so the caller knows
    // what to fix without reading the log.
    private static String fieldErrors(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return message.isEmpty() ? "Request validation failed" : message;
    }

    private static ResponseEntity<ErrorResponse> response(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(error, message));
    }

    // The message of a client error may carry payload data, so it is never logged at info level.
    private static void logClientError(HttpServletRequest request, String error) {
        log.debug("httpClientError method={} path={} error={}",
                request.getMethod(), request.getRequestURI(), error);
    }
}
