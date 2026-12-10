package com.patientportal.presentation.exception;

import com.patientportal.presentation.controller.AdminReminderSettingsController;
import com.patientportal.presentation.controller.PatientNotificationController;
import com.patientportal.presentation.dto.response.ApiErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static com.patientportal.presentation.exception.GlobalExceptionHandler.buildErrorResponse;

@RestControllerAdvice(assignableTypes = {PatientNotificationController.class, AdminReminderSettingsController.class})
public class NotificationExceptionHandler {
    @ExceptionHandler({ServletRequestBindingException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ApiErrorResponse> invalidRequest() {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid notification request");
    }
}
