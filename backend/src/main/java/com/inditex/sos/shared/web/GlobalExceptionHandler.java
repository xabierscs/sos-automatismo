package com.inditex.sos.shared.web;

import com.inditex.sos.connection.application.OperationInProgressException;
import com.inditex.sos.grids.application.GridOperationInProgressException;
import com.inditex.sos.grids.application.GridSessionNotFoundException;
import com.inditex.sos.reports.application.ReportAlreadyRunningException;
import com.inditex.sos.reports.application.ReportNotFoundException;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(OperationInProgressException.class)
    public ResponseEntity<ApiError> operationInProgress(OperationInProgressException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("CONNECTION_OPERATION_IN_PROGRESS", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(ReportAlreadyRunningException.class)
    public ResponseEntity<ApiError> reportAlreadyRunning(ReportAlreadyRunningException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("REPORT_ALREADY_RUNNING", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(ReportNotFoundException.class)
    public ResponseEntity<ApiError> reportNotFound(ReportNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("REPORT_NOT_FOUND", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(GridOperationInProgressException.class)
    public ResponseEntity<ApiError> gridOperationInProgress(GridOperationInProgressException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("GRID_OPERATION_IN_PROGRESS", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(GridSessionNotFoundException.class)
    public ResponseEntity<ApiError> gridSessionNotFound(GridSessionNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("GRID_SESSION_NOT_FOUND", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> illegalArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
                .body(new ApiError("INVALID_ARGUMENT", exception.getMessage(), Instant.now()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst().map(error -> error.getDefaultMessage())
                .orElse("Peticion no valida");
        return ResponseEntity.badRequest()
                .body(new ApiError("VALIDATION_ERROR", message, Instant.now()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> resourceNotFound(NoResourceFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("RESOURCE_NOT_FOUND", "Recurso no encontrado", Instant.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception exception) {
        LOGGER.error("Error no controlado", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("INTERNAL_ERROR", "Error interno", Instant.now()));
    }
}
