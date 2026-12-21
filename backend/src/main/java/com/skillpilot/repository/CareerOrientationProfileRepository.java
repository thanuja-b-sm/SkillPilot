package com.skillpilot.repository;

import com.skillpilot.entity.CareerOrientationProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CareerOrientationProfileRepository extends JpaRepository<CareerOrientationProfile, String> {
    List<CareerOrientationProfile> findByCareerId(String careerId);
    List<CareerOrientationProfile> findByCareerIdIn(List<String> careerIds);
}
