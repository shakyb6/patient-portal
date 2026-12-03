
package com.patientportal.application.patient;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.exception.PatientAccessDeniedException;
import com.patientportal.application.patient.exception.PatientNotFoundException;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.patient.model.Address;
import com.patientportal.domain.patient.model.EmergencyContact;
import com.patientportal.domain.patient.model.Patient;
import com.patientportal.domain.patient.repository.PatientRepository;
import org.springframework.stereotype.Service;

@Service
public class PatientProfileService {

    private final PatientRepository patientRepository;

    public PatientProfileService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    public Patient getMyProfile(AuthenticatedUser user) {

        // Only patient accounts can retrieve patient profiles.
        if (user.holderType() != AccountHolderType.PATIENT) {
            throw new PatientAccessDeniedException(
                    "Only patients can access patient profiles"
            );
        }

        // Retrieve the patient using the authenticated user's holder ID.
        return patientRepository.findById(user.holderId())
                .orElseThrow(() ->
                        new PatientNotFoundException("Patient record not found")
                );
    }

    public Patient updateMyProfile(
            AuthenticatedUser user,
            String phoneNumber,
            Address address,
            EmergencyContact emergencyContact) {

        if (user.holderType() != AccountHolderType.PATIENT) {
            throw new PatientAccessDeniedException(
                    "Only patients can update patient profiles"
            );
        }

        Patient existingPatient = patientRepository.findById(user.holderId())
                .orElseThrow(() ->
                        new PatientNotFoundException("Patient record not found"));

        Patient updatedPatient = existingPatient.withUpdatedContactDetails(
                phoneNumber,
                address,
                emergencyContact
        );

        patientRepository.save(updatedPatient);

        return updatedPatient;
    }
}
