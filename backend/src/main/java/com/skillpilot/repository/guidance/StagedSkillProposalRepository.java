package com.skillpilot.repository.guidance;

import com.skillpilot.entity.guidance.StagedSkillProposal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StagedSkillProposalRepository extends JpaRepository<StagedSkillProposal, String> {
    Optional<StagedSkillProposal> findByProposedSkillId(String proposedSkillId);
    boolean existsByProposedSkillId(String proposedSkillId);
    List<StagedSkillProposal> findByReviewStatusOrderByProposedSkillIdAsc(String reviewStatus);
    List<StagedSkillProposal> findAllByOrderByProposedSkillIdAsc();
}
