package com.example.newcomin.dto;

import com.example.newcomin.entity.Facility;
import jakarta.validation.constraints.NotBlank;

// 시설 등록·수정 요청 (필수값이 같다). facilityId 칸이 없어서 등록으로 기존 시설을 덮어쓸 수 없다.
public record FacilityRequest(@NotBlank(message = "시설 이름은 필수입니다.") String facilityName) {

    public Facility toEntity() {
        Facility facility = new Facility();
        facility.setFacilityName(facilityName);
        return facility;
    }
}
