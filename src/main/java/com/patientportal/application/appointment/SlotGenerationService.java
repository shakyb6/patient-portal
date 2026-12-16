package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.model.AppointmentPreferences;
import com.patientportal.domain.appointment.model.AppointmentProposal;
import com.patientportal.domain.appointment.model.ResourceRequirements;
import com.patientportal.domain.appointment.model.TimeSlot;
import com.patientportal.domain.appointment.model.VisitType;
import com.patientportal.domain.appointment.policy.ClinicSchedulingPolicy;
import com.patientportal.domain.appointment.policy.VisitSchedulingPolicy;
import com.patientportal.domain.resource.model.ResourceReference;
import com.patientportal.domain.resource.repository.FacilityRepository;
import com.patientportal.domain.resource.repository.RoomRepository;
import com.patientportal.domain.resource.service.ResourceAvailabilityService;
import com.patientportal.domain.staff.model.StaffType;
import com.patientportal.domain.staff.repository.StaffRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static com.patientportal.domain.appointment.model.ResourceType.DOCTOR;
import static com.patientportal.domain.appointment.model.ResourceType.FACILITY;
import static com.patientportal.domain.appointment.model.ResourceType.NURSE;
import static com.patientportal.domain.appointment.model.ResourceType.ROOM;

@Service
public class SlotGenerationService {
    private static final int SLOT_STEP_MINUTES = 15;
    private static final Comparator<AppointmentProposal> CHRONOLOGICAL_ORDER =
            Comparator.comparing((AppointmentProposal proposal) -> proposal.timeSlot().startTime())
                    .thenComparing(AppointmentProposal::facilityId)
                    .thenComparing(AppointmentProposal::roomId)
                    .thenComparing(AppointmentProposal::doctorId, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(AppointmentProposal::nurseId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final VisitSchedulingPolicy visitPolicy;
    private final ClinicSchedulingPolicy clinicPolicy;
    private final ResourceAvailabilityService availability;
    private final StaffRepository staff;
    private final FacilityRepository facilities;
    private final RoomRepository rooms;

    public SlotGenerationService(
            VisitSchedulingPolicy visitPolicy, ClinicSchedulingPolicy clinicPolicy, ResourceAvailabilityService availability,
            StaffRepository staff, FacilityRepository facilities, RoomRepository rooms
    ) {
        this.visitPolicy = visitPolicy;
        this.clinicPolicy = clinicPolicy;
        this.availability = availability;
        this.staff = staff;
        this.facilities = facilities;
        this.rooms = rooms;
    }

    @Transactional(readOnly = true)
    public List<AppointmentProposal> generate(
            VisitType visitType, AppointmentPreferences preferences, LocalDateTime now,
            LocalDate from, LocalDate through, int maxResults
    ) {
        return generate(visitType, preferences, now, from, through, maxResults, null);
    }

    @Transactional(readOnly = true)
    public List<AppointmentProposal> generate(
            VisitType visitType, AppointmentPreferences preferences, LocalDateTime now,
            LocalDate from, LocalDate through, int maxResults, TimeSlot excluded
    ) {
        return generate(visitType, preferences, now, from, through, maxResults, excluded, List.of(),
                preferenceOrder(preferences));
    }

    @Transactional(readOnly = true)
    public List<AppointmentProposal> generateEarliest(
            VisitType visitType, AppointmentPreferences preferences, LocalDateTime now,
            LocalDate from, LocalDate through, int maxResults
    ) {
        return generateEarliest(visitType, preferences, now, from, through, maxResults, null);
    }

    @Transactional(readOnly = true)
    public List<AppointmentProposal> generateEarliest(
            VisitType visitType, AppointmentPreferences preferences, LocalDateTime now,
            LocalDate from, LocalDate through, int maxResults, TimeSlot excluded
    ) {
        return generate(visitType, preferences, now, from, through, maxResults, excluded, List.of(),
                earliestOrder(preferences));
    }

    @Transactional(readOnly = true)
    public List<AppointmentProposal> generateAvoidingPatientSlots(
            VisitType visitType, AppointmentPreferences preferences, LocalDateTime now, LocalDate from, LocalDate through,
            int maxResults, TimeSlot excluded, List<TimeSlot> blockedSlots, boolean earliest
    ) {
        return generate(visitType, preferences, now, from, through, maxResults, excluded, blockedSlots,
                earliest ? earliestOrder(preferences) : preferenceOrder(preferences));
    }

    private static Comparator<AppointmentProposal> earliestOrder(AppointmentPreferences preferences) {
        return Comparator.comparing((AppointmentProposal proposal) -> proposal.timeSlot().startTime())
                .thenComparing(preferenceOrder(preferences));
    }

    private List<AppointmentProposal> generate(
            VisitType visitType, AppointmentPreferences preferences, LocalDateTime now,
            LocalDate from, LocalDate through, int maxResults, TimeSlot excluded, List<TimeSlot> blockedSlots,
            Comparator<AppointmentProposal> order
    ) {
        if (now == null || from == null || through == null) {
            throw new IllegalArgumentException("Current time and search dates are required");
        }
        if (through.isBefore(from) || maxResults <= 0) {
            throw new IllegalArgumentException("Search dates must be in order and result limit must be positive");
        }
        VisitSchedulingPolicy.Rule rule = visitPolicy.forVisitType(visitType);
        LocalDate today = now.toLocalDate();
        LocalDate horizon = today.plusDays(clinicPolicy.getMaxBookingDays());
        LocalDate firstDate = from.isBefore(today) ? today : from;
        LocalDate lastDate = through.isAfter(horizon) ? horizon : through;
        if (lastDate.isBefore(firstDate)) {
            return List.of();
        }

        ResourceRequirements required = rule.resourceRequirements();
        List<String> doctors = required.requires(DOCTOR) ? doctorIds(preferences) : List.of();
        List<String> nurses = required.requires(NURSE) ? staffIds(StaffType.NURSE) : List.of();
        if ((required.requires(DOCTOR) && doctors.isEmpty()) || (required.requires(NURSE) && nurses.isEmpty())) {
            return List.of();
        }
        Map<String, List<ResourceReference>> roomsByFacility = discoverRooms();
        if (roomsByFacility.isEmpty()) {
            return List.of();
        }

        List<AppointmentProposal> candidates = new ArrayList<>();
        for (LocalDate date = firstDate; !date.isAfter(lastDate); date = date.plusDays(1)) {
            if (!clinicPolicy.isWorkingDay(date)) {
                continue;
            }
            LocalDateTime closing = date.atTime(clinicPolicy.getClosingTime());
            LocalDateTime latestStart = closing.minus(rule.duration());
            for (LocalDateTime start = date.atTime(clinicPolicy.getOpeningTime()); !start.isAfter(latestStart);
                    start = start.plusMinutes(SLOT_STEP_MINUTES)) {
                if (start.isAfter(now)) {
                    TimeSlot slot = new TimeSlot(start, start.plus(rule.duration()));
                    if (!slot.equals(excluded) && blockedSlots.stream().noneMatch(slot::overlaps)) {
                        addCandidates(candidates, roomsByFacility, required, doctors, nurses, slot);
                    }
                }
            }
        }

        return candidates.stream().sorted(order).limit(maxResults).toList();
    }

    private Map<String, List<ResourceReference>> discoverRooms() {
        Map<String, List<ResourceReference>> roomsByFacility = new HashMap<>();
        for (var facility : facilities.findActive()) {
            String facilityId = facility.getFacilityId();
            List<ResourceReference> matchingRooms = rooms.findActiveByFacilityId(facilityId).stream()
                    .filter(room -> facilityId.equals(room.getFacilityId()))
                    .map(room -> new ResourceReference(ROOM, room.getRoomId()))
                    .sorted(Comparator.comparing(ResourceReference::resourceId))
                    .toList();
            if (!matchingRooms.isEmpty()) {
                roomsByFacility.put(facilityId, matchingRooms);
            }
        }
        return roomsByFacility;
    }

    private List<String> doctorIds(AppointmentPreferences preferences) {
        String preferred = preferences == null ? null : preferences.preferredDoctorId();
        return staffIds(StaffType.DOCTOR).stream()
                .sorted(Comparator.comparing((String id) -> !id.equals(preferred)).thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    private List<String> staffIds(StaffType type) {
        return staff.findActiveByType(type).stream().map(member -> member.getStaffId()).sorted().toList();
    }

    private void addCandidates(
            List<AppointmentProposal> candidates, Map<String, List<ResourceReference>> roomsByFacility,
            ResourceRequirements required, List<String> doctors, List<String> nurses, TimeSlot slot
    ) {
        String doctor = doctors.stream()
                .filter(id -> availability.isAvailable(new ResourceReference(DOCTOR, id), slot)).findFirst().orElse(null);
        if (required.requires(DOCTOR) && doctor == null) {
            return;
        }
        String nurse = nurses.stream()
                .filter(id -> availability.isAvailable(new ResourceReference(NURSE, id), slot)).findFirst().orElse(null);
        if (required.requires(NURSE) && nurse == null) {
            return;
        }

        for (var entry : roomsByFacility.entrySet()) {
            String facilityId = entry.getKey();
            if (availability.isAvailable(new ResourceReference(FACILITY, facilityId), slot)) {
                Optional<ResourceReference> room = entry.getValue().stream()
                        .filter(reference -> availability.isAvailable(reference, slot)).findFirst();
                room.ifPresent(reference -> candidates.add(
                        new AppointmentProposal(slot, doctor, nurse, reference.resourceId(), facilityId)));
            }
        }
    }

    private static Comparator<AppointmentProposal> preferenceOrder(AppointmentPreferences preferences) {
        if (preferences == null) {
            return CHRONOLOGICAL_ORDER;
        }
        return Comparator
                .comparing((AppointmentProposal proposal) -> !proposal.facilityId().equals(preferences.preferredFacilityId()))
                .thenComparing(proposal -> !Objects.equals(proposal.doctorId(), preferences.preferredDoctorId()))
                .thenComparing(proposal -> !proposal.timeSlot().startTime().toLocalDate().equals(preferences.preferredDate()))
                .thenComparing(proposal -> !fitsPreferredTimes(proposal.timeSlot(), preferences))
                .thenComparing(CHRONOLOGICAL_ORDER);
    }

    private static boolean fitsPreferredTimes(TimeSlot slot, AppointmentPreferences preferences) {
        LocalTime preferredStart = preferences.preferredStartTime();
        LocalTime preferredEnd = preferences.preferredEndTime();
        return (preferredStart == null || !slot.startTime().toLocalTime().isBefore(preferredStart))
                && (preferredEnd == null || !slot.endTime().toLocalTime().isAfter(preferredEnd));
    }
}
