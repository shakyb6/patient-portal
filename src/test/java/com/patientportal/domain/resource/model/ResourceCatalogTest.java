package com.patientportal.domain.resource.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResourceCatalogTest {
    private static final Facility FACILITY = Facility.create("facility-1", "Main clinic");

    @Test
    void createsActiveFacilityAndRooms() {
        Room first = Room.create("room-1", "Consultation room", FACILITY);
        Room second = Room.create("room-2", "Procedure room", FACILITY);

        assertThat(FACILITY.getFacilityId()).isEqualTo("facility-1");
        assertThat(FACILITY.getName()).isEqualTo("Main clinic");
        assertThat(FACILITY.isActive()).isTrue();
        assertThat(first.getRoomId()).isEqualTo("room-1");
        assertThat(first.getName()).isEqualTo("Consultation room");
        assertThat(first.isActive()).isTrue();
        assertThat(first.getFacilityId()).isEqualTo(FACILITY.getFacilityId());
        assertThat(second.getFacilityId()).isEqualTo(FACILITY.getFacilityId());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsMissingCatalogIds(String invalidId) {
        assertThatThrownBy(() -> Facility.create(invalidId, "Main clinic"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Room.create(invalidId, "Consultation room", FACILITY))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsMissingCatalogNames(String invalidName) {
        assertThatThrownBy(() -> Facility.create("facility-2", invalidName))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Room.create("room-1", invalidName, FACILITY))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsRoomWithoutFacility() {
        assertThatThrownBy(() -> Room.create("room-1", "Consultation room", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deactivatesWithoutChangingIdentityOrMembership() {
        Room room = Room.create("room-1", "Consultation room", FACILITY);

        Facility inactiveFacility = FACILITY.deactivate();
        Room inactiveRoom = room.deactivate();

        assertThat(inactiveFacility.isActive()).isFalse();
        assertThat(inactiveFacility.getFacilityId()).isEqualTo(FACILITY.getFacilityId());
        assertThat(inactiveFacility.getName()).isEqualTo(FACILITY.getName());
        assertThat(inactiveRoom.isActive()).isFalse();
        assertThat(inactiveRoom.getRoomId()).isEqualTo(room.getRoomId());
        assertThat(inactiveRoom.getName()).isEqualTo(room.getName());
        assertThat(inactiveRoom.getFacilityId()).isEqualTo(inactiveFacility.getFacilityId());
        assertThat(FACILITY.isActive()).isTrue();
        assertThat(room.isActive()).isTrue();
    }
}
