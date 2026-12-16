package com.patientportal.presentation.dto.response;

import com.patientportal.domain.appointment.model.Appointment;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.AppointmentSummary;
import com.patientportal.domain.resource.model.Facility;
import com.patientportal.domain.resource.model.Room;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.staff.model.Staff;
import com.patientportal.domain.staff.repository.StaffRepository;
import com.patientportal.presentation.dto.response.AppointmentResponse.PatientProposal;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

@Component
public class PatientAppointmentResponses {
    private final FacilityRepository facilities;
    private final StaffRepository staff;
    private final RoomRepository rooms;

    public PatientAppointmentResponses(FacilityRepository facilities, StaffRepository staff, RoomRepository rooms) {
        this.facilities = facilities;
        this.staff = staff;
        this.rooms = rooms;
    }

    public AppointmentResponse detail(Appointment appointment) {
        return detail(appointment, null);
    }

    public AppointmentResponse detail(Appointment appointment, String originalAppointmentId) {
        return AppointmentResponse.from(appointment, originalAppointmentId, slotMapper());
    }

    public List<AppointmentResponse> details(List<Appointment> appointments) {
        var slots = slotMapper();
        return appointments.stream().map(appointment -> AppointmentResponse.from(appointment, null, slots)).toList();
    }

    public List<AppointmentSummaryResponse> summaries(List<AppointmentSummary> appointments) {
        var slots = slotMapper();
        return appointments.stream().map(appointment -> AppointmentSummaryResponse.from(appointment, slots)).toList();
    }

    public List<AppointmentSummaryResponse> staffSummaries(
            List<AppointmentSummary> appointments, Map<String, String> names) {
        var slots = slotMapper();
        return appointments.stream()
                .map(appointment -> AppointmentSummaryResponse.forStaff(appointment, slots, names.get(appointment.patientId())))
                .toList();
    }

    public StaffAppointmentResponse staffDetail(Appointment appointment, String patientName) {
        return StaffAppointmentResponse.from(appointment, slotMapper(), patientName);
    }

    private Function<AppointmentProposal, PatientProposal> slotMapper() {
        Map<String, Optional<String>> facilityNames = new HashMap<>();
        Map<String, Optional<String>> staffNames = new HashMap<>();
        Map<String, Optional<String>> roomNames = new HashMap<>();
        return proposal -> {
            if (proposal == null) {
                return null;
            }
            String facilityName = facilityNames.computeIfAbsent(proposal.facilityId(),
                    id -> facilities.findById(id).map(Facility::getName)).orElse(null);
            String doctorName = staffName(staffNames, proposal.doctorId());
            String nurseName = staffName(staffNames, proposal.nurseId());
            String roomName = proposal.roomId() == null ? null : roomNames.computeIfAbsent(proposal.roomId(),
                    id -> rooms.findById(id).map(Room::getName)).orElse("Assigned room");
            return new PatientProposal(proposal.timeSlot().startTime(), proposal.timeSlot().endTime(),
                    proposal.facilityId(), proposal.doctorId(), proposal.nurseId(),
                    facilityName, doctorName, nurseName, roomName, proposal.holdExpiresAt());
        };
    }

    private String staffName(Map<String, Optional<String>> names, String id) {
        return id == null ? null : names.computeIfAbsent(id, key -> staff.findById(key).map(Staff::getFullName)).orElse(null);
    }
}
