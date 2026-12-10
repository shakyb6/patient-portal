package com.patientportal.presentation.exception;

import com.patientportal.application.appointment.exception.AppointmentAccessDeniedException;
import com.patientportal.application.appointment.exception.AppointmentNotFoundException;
import com.patientportal.domain.appointment.exception.AppointmentStatusConflictException;
import com.patientportal.presentation.controller.PatientAppointmentController;
import com.patientportal.presentation.controller.StaffAppointmentController;
import com.patientportal.presentation.dto.AppointmentDraftFields.InvalidDraftException;
import com.patientportal.presentation.dto.response.ApiErrorResponse;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static com.patientportal.presentation.exception.GlobalExceptionHandler.buildErrorResponse;

@RestControllerAdvice(assignableTypes = {PatientAppointmentController.class, StaffAppointmentController.class})
public class AppointmentExceptionHandler {
    @ExceptionHandler(AppointmentNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound() {
        return buildErrorResponse(HttpStatus.NOT_FOUND, "Appointment not found");
    }

    @ExceptionHandler(AppointmentAccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied() {
        return buildErrorResponse(HttpStatus.FORBIDDEN, "Appointment access denied");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableRequest() {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid appointment request JSON");
    }

    @ExceptionHandler(InvalidDraftException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidDraft(InvalidDraftException exception) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler({HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
            ServletRequestBindingException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidParameters() {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid appointment query parameters");
    }

    @ExceptionHandler(AppointmentStatusConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleStatusConflict(AppointmentStatusConflictException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorResponse> handleConcurrentUpdate() {
        return buildErrorResponse(HttpStatus.CONFLICT, "Appointment was updated by another request");
    }
}
