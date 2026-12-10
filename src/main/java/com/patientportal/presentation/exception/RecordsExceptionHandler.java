package com.patientportal.presentation.exception;

import com.patientportal.application.records.PatientRecordNotFoundException;
import com.patientportal.domain.records.model.InsurancePolicy.InsuranceReviewConflictException;
import com.patientportal.presentation.controller.PatientInsuranceController;
import com.patientportal.presentation.controller.PatientRecordsController;
import com.patientportal.presentation.controller.StaffInsuranceController;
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

@RestControllerAdvice(assignableTypes = {PatientInsuranceController.class, StaffInsuranceController.class,
        PatientRecordsController.class})
public class RecordsExceptionHandler {
    @ExceptionHandler(PatientRecordNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> notFound(PatientRecordNotFoundException failure) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, failure.getMessage());
    }

    @ExceptionHandler({InsuranceReviewConflictException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ApiErrorResponse> conflict() {
        return buildErrorResponse(HttpStatus.CONFLICT, "Insurance submission has already been reviewed");
    }

    @ExceptionHandler({ServletRequestBindingException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ApiErrorResponse> invalidRequest() {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid patient records request");
    }
}
