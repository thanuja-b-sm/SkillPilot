package com.skillpilot.repository;

import com.skillpilot.entity.CareerTransferableRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CareerTransferableRoleRepository extends JpaRepository<CareerTransferableRole, String> {
    List<CareerTransferableRole> findByCareerId(String careerId);
    List<CareerTransferableRole> findByCareerIdIn(List<String> careerIds);
}
