package com.example.newcomin.controller;

import com.example.newcomin.dto.FacilityRequest;
import com.example.newcomin.dto.FacilityResponse;
import com.example.newcomin.service.FacilityService;
import com.example.newcomin.entity.Facility;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("api/facilities")
public class FacilityController {

    private FacilityService facilityService;

    // 등록
    @PostMapping
    public ResponseEntity<FacilityResponse> createFacility(@Valid @RequestBody FacilityRequest request){
        Facility savedFacility = facilityService.createFacility(request.toEntity());
        return new ResponseEntity<>(FacilityResponse.from(savedFacility), HttpStatus.CREATED);
    }

    // 조회
    @GetMapping("/{facilityId}")
    public ResponseEntity<FacilityResponse> getFacilityById(@PathVariable("facilityId") Long facilityId){
        Facility facility = facilityService.getFacilityById(facilityId);
        return new ResponseEntity<>(FacilityResponse.from(facility), HttpStatus.OK);
    }

    @GetMapping
    public ResponseEntity<List<FacilityResponse>> getAllFacilities(){
        List<Facility> facilities = facilityService.getAllFacilities();
        return new ResponseEntity<>(facilities.stream().map(FacilityResponse::from).toList(), HttpStatus.OK);
    }

    // 수정
    @PutMapping("/{facilityId}")
    public ResponseEntity<FacilityResponse> updateFacility(@PathVariable("facilityId") Long facilityId,
                                                   @Valid @RequestBody FacilityRequest request){
        Facility facility = request.toEntity();
        facility.setFacilityId(facilityId);
        Facility updatedFacility = facilityService.updateFacility(facility);
        return new ResponseEntity<>(FacilityResponse.from(updatedFacility), HttpStatus.OK);
    }

}
