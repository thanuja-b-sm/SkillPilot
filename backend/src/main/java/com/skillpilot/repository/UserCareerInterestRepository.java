package com.skillpilot.repository;

import com.skillpilot.entity.CareerPreference;
import com.skillpilot.entity.UserCareerInterest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserCareerInterestRepository extends JpaRepository<UserCareerInterest, String> {
    @EntityGraph(attributePaths = {"career"})
    List<UserCareerInterest> findByUserId(String userId);

    @EntityGraph(attributePaths = {"career"})
    List<UserCareerInterest> findByUserIdAndPreferenceIn(String userId, List<CareerPreference> preferences);

    Optional<UserCareerInterest> findByUserIdAndCareerId(String userId, String careerId);

    void deleteByUserId(String userId);
}
