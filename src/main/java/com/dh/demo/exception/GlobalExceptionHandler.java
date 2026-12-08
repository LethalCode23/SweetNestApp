package com.dh.demo.exception;

import com.dh.demo.common.ApiResponseCode;
import com.dh.demo.dto.response.ApiResponse;
import com.dh.demo.exception.BusinessRuleException;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationErrors(MethodArgumentNotValidException ex) {

        String errs = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));

        return buildError("Datos inválidos: " + errs, HttpStatus.BAD_REQUEST, ApiResponseCode.VALIDATION_ERROR);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadCredentials(BadCredentialsException ex) {
        return buildError("Credenciales inválidas", HttpStatus.UNAUTHORIZED, ApiResponseCode.INVALID_CREDENTIALS);
    }

    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleUserNotFound(UsernameNotFoundException ex) {
        return buildError("Usuario no encontrado", HttpStatus.NOT_FOUND, ApiResponseCode.USER_NOT_FOUND);
    }

    @ExceptionHandler(HotelNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleHotelNotFound(HotelNotFoundException ex) {
        return buildError(ex.getMessage(), HttpStatus.NOT_FOUND, ApiResponseCode.HOTEL_NOT_FOUND);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleEntityNotFound(EntityNotFoundException ex) {
        return buildError(ex.getMessage(), HttpStatus.NOT_FOUND, ApiResponseCode.RESOURCE_NOT_FOUND);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex) {

        log.error("Error no controlado", ex);
        return buildError("Error interno del servidor", HttpStatus.INTERNAL_SERVER_ERROR, ApiResponseCode.INTERNAL_ERROR);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessRule(BusinessRuleException ex) {
        return buildError(ex.getMessage(), ex.getStatus(), ex.getCode());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
        return buildError("No se puede eliminar: el registro tiene datos dependientes",
                HttpStatus.CONFLICT, ApiResponseCode.DEPENDENT_RECORDS_EXIST);
    }

    @ExceptionHandler(EmailSendingException.class)
    public ResponseEntity<ApiResponse<Void>> handleEmailSending(EmailSendingException ex) {
        return buildError(ex.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR, ApiResponseCode.EMAIL_SENDING_ERROR);
    }

    private ResponseEntity<ApiResponse<Void>> buildError(String message, HttpStatus status, ApiResponseCode code) {
        ApiResponse<Void> body = ApiResponse.error(message, code);
        return ResponseEntity.status(status).body(body);
    }
}