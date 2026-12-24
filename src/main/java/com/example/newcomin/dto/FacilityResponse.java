package com.example.newcomin.dto;

import com.example.newcomin.entity.Facility;

public record FacilityResponse(Long facilityId, String facilityName) {

    public static FacilityResponse from(Facility facility) {
        if (facility == null) return null;
        return new FacilityResponse(facility.getFacilityId(), facility.getFacilityName());
    }
}
