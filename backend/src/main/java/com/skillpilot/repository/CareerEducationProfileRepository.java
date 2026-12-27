package com.skillpilot.repository;

import com.skillpilot.entity.CareerEducationProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CareerEducationProfileRepository extends JpaRepository<CareerEducationProfile, String> {
    List<CareerEducationProfile> findByCareerId(String careerId);
    List<CareerEducationProfile> findByCareerIdIn(List<String> careerIds);
}
