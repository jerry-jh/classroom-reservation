package com.example.newcomin.service.impl;

import com.example.newcomin.entity.Facility;
import com.example.newcomin.exception.NotFoundException;
import com.example.newcomin.repository.FacilityRepository;
import com.example.newcomin.service.FacilityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class FacilityServiceImpl implements FacilityService {

    private final FacilityRepository facilityRepository;

    @Autowired
    public FacilityServiceImpl(FacilityRepository facilityRepository) {
        this.facilityRepository = facilityRepository;
    }

    @Override
    public Facility createFacility(Facility facility){
        return facilityRepository.save(facility);
    }

    @Override
    public Facility getFacilityById(Long facilityId) {
        return facilityRepository.findById(facilityId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 시설입니다."));
    }
    @Override
    public List<Facility> getAllFacilities(){
        return facilityRepository.findAll();
    }

    @Override
    public Facility updateFacility(Facility facility){
        Facility existingFacility = getFacilityById(facility.getFacilityId());
        existingFacility.setFacilityName(facility.getFacilityName());
        return facilityRepository.save(existingFacility);
    }
}
