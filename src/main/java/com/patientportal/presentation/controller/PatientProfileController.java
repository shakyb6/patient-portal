
package com.patientportal.presentation.controller;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.PatientProfileService;
import com.patientportal.domain.patient.model.Address;
import com.patientportal.domain.patient.model.EmergencyContact;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.presentation.dto.request.PatientProfileUpdateRequest;
import com.patientportal.presentation.dto.response.*;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/patient")
public class PatientProfileController {

    private final PatientProfileService patientProfileService;

    public PatientProfileController(
            PatientProfileService patientProfileService) {
        this.patientProfileService = patientProfileService;
    }

    @GetMapping("/profile")
    public ResponseEntity<PatientProfileResponse> getMyProfile(
            @AuthenticationPrincipal AuthenticatedUser user) {

        Patient patient = patientProfileService.getMyProfile(user);

        AddressResponse address = null;

        if (patient.getAddress() != null) {
            address = new AddressResponse(
                    patient.getAddress().addressLine1(),
                    patient.getAddress().addressLine2(),
                    patient.getAddress().city(),
                    patient.getAddress().state(),
                    patient.getAddress().postalCode(),
                    patient.getAddress().country()
            );
        }

        EmergencyContactResponse emergencyContact = null;

        if (patient.getEmergencyContact() != null) {
            emergencyContact = new EmergencyContactResponse(
                    patient.getEmergencyContact().contactName(),
                    patient.getEmergencyContact().relationship(),
                    patient.getEmergencyContact().phoneNumber()
            );
        }

        PatientProfileResponse response = new PatientProfileResponse(
                patient.getPatientId(),
                patient.getFullName(),
                patient.getEmail(),
                patient.getPhoneNumber(),
                address,
                emergencyContact
        );

        return ResponseEntity.ok(response);
    }

    @PutMapping("/profile")
    public ResponseEntity<PatientProfileResponse> updateMyProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody PatientProfileUpdateRequest request) {

        Address address = new Address(
                request.address().addressLine1(),
                request.address().addressLine2(),
                request.address().city(),
                request.address().state(),
                request.address().postalCode(),
                request.address().country()
        );

        EmergencyContact emergencyContact = new EmergencyContact(
                request.emergencyContact().contactName(),
                request.emergencyContact().relationship(),
                request.emergencyContact().phoneNumber()
        );

        Patient updatedPatient = patientProfileService.updateMyProfile(
                user,
                request.phoneNumber(),
                address,
                emergencyContact
        );

        PatientProfileResponse response = new PatientProfileResponse(
                updatedPatient.getPatientId(),
                updatedPatient.getFullName(),
                updatedPatient.getEmail(),
                updatedPatient.getPhoneNumber(),
                new AddressResponse(
                        updatedPatient.getAddress().addressLine1(),
                        updatedPatient.getAddress().addressLine2(),
                        updatedPatient.getAddress().city(),
                        updatedPatient.getAddress().state(),
                        updatedPatient.getAddress().postalCode(),
                        updatedPatient.getAddress().country()
                ),
                new EmergencyContactResponse(
                        updatedPatient.getEmergencyContact().contactName(),
                        updatedPatient.getEmergencyContact().relationship(),
                        updatedPatient.getEmergencyContact().phoneNumber()
                )
        );

        return ResponseEntity.ok(response);
    }
}
