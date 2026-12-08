package com.dh.demo.exception;

import com.dh.demo.common.ApiResponseCode;
import org.springframework.http.HttpStatus;

/** Registro con un email que ya tiene cuenta (409 / 1002). */
public class EmailAlreadyExistsException extends BusinessRuleException {
    public EmailAlreadyExistsException(String message) {
        super(message, ApiResponseCode.EMAIL_ALREADY_EXISTS, HttpStatus.CONFLICT);
    }
}
