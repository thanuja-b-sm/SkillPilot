package com.skillpilot.repository;

import com.skillpilot.entity.UserInterestDomain;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserInterestDomainRepository extends JpaRepository<UserInterestDomain, String> {
    List<UserInterestDomain> findByUserId(String userId);
    void deleteByUserId(String userId);
    boolean existsByUserIdAndDomain(String userId, String domain);
}
