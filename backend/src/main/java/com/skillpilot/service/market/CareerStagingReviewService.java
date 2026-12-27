package com.skillpilot.service.market;

import com.skillpilot.dto.request.BulkApproveRequest;
import com.skillpilot.dto.request.StagedReviewActionRequest;
import com.skillpilot.dto.response.StagedCareerResponse;
import com.skillpilot.entity.StagedCareerRecord;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.StagedCareerRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CareerStagingReviewService {

    private final StagedCareerRecordRepository stagedRecordRepository;

    @Transactional(readOnly = true)
    public Page<StagedCareerResponse> getStagedRecords(String status, Pageable pageable) {
        String filterStatus = (status != null && !status.isBlank()) ? status.toUpperCase() : "PENDING_REVIEW";
        return stagedRecordRepository.findByReviewStatusOrderByCreatedAtDesc(filterStatus, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public StagedCareerResponse getStagedRecord(String id) {
        StagedCareerRecord record = stagedRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("StagedCareerRecord", "id", id));
        return toResponse(record);
    }

    @Transactional
    public StagedCareerResponse reviewRecord(String id, StagedReviewActionRequest req, String adminEmail) {
        StagedCareerRecord record = stagedRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("StagedCareerRecord", "id", id));

        String action = req.getAction().toUpperCase();
        switch (action) {
            case "APPROVE":
                record.setReviewStatus("APPROVED");
                break;
            case "REJECT":
                record.setReviewStatus("REJECTED");
                break;
            case "MERGE":
                record.setReviewStatus("MERGED");
                break;
            case "DEFER":
                record.setReviewStatus("DEFERRED");
                break;
            default:
                throw new BadRequestException("Invalid review action: " + action + ". Allowed: APPROVE, REJECT, MERGE, DEFER");
        }

        if (req.getEditedTitle() != null && !req.getEditedTitle().isBlank()) {
            record.setProposedTitle(req.getEditedTitle().trim());
        }
        if (req.getEditedCategory() != null && !req.getEditedCategory().isBlank()) {
            record.setProposedCategory(req.getEditedCategory().trim());
        }
        if (req.getEditedDescription() != null && !req.getEditedDescription().isBlank()) {
            record.setProposedDescription(req.getEditedDescription().trim());
        }

        record.setReviewedBy(adminEmail != null ? adminEmail : "admin@skillpilot.io");
        record.setReviewedAt(LocalDateTime.now());

        record = stagedRecordRepository.save(record);
        log.info("Admin [{}] performed [{}] on staged career record [{}: {}]",
                adminEmail, action, record.getId(), record.getProposedTitle());

        return toResponse(record);
    }

    @Transactional
    public int bulkApprove(BulkApproveRequest req, String adminEmail) {
        List<StagedCareerRecord> candidates;
        if (req.getIngestionRunId() != null && !req.getIngestionRunId().isBlank()) {
            candidates = stagedRecordRepository.findByIngestionRunIdOrderByCreatedAtDesc(req.getIngestionRunId(), Pageable.unpaged()).getContent();
        } else {
            candidates = stagedRecordRepository.findByReviewStatus("PENDING_REVIEW");
        }

        int approvedCount = 0;
        for (StagedCareerRecord rec : candidates) {
            if ("PENDING_REVIEW".equalsIgnoreCase(rec.getReviewStatus())) {
                if (Boolean.TRUE.equals(req.getOnlyHighConfidence()) && !"HIGH".equalsIgnoreCase(rec.getConfidence())) {
                    continue; // Skip lower-confidence records from automated bulk approval
                }
                rec.setReviewStatus("APPROVED");
                rec.setReviewedBy(adminEmail != null ? adminEmail : "admin@skillpilot.io");
                rec.setReviewedAt(LocalDateTime.now());
                stagedRecordRepository.save(rec);
                approvedCount++;
            }
        }

        log.info("Bulk approved {} staged career records by admin [{}]", approvedCount, adminEmail);
        return approvedCount;
    }

    public StagedCareerResponse toResponse(StagedCareerRecord record) {
        return StagedCareerResponse.builder()
                .id(record.getId())
                .ingestionRunId(record.getIngestionRun() != null ? record.getIngestionRun().getId() : null)
                .source(record.getSource())
                .sourceExternalId(record.getSourceExternalId())
                .sourceTitle(record.getSourceTitle())
                .proposedCareerId(record.getProposedCareerId())
                .proposedTitle(record.getProposedTitle())
                .proposedCategory(record.getProposedCategory())
                .proposedDescription(record.getProposedDescription())
                .changeType(record.getChangeType())
                .reviewStatus(record.getReviewStatus())
                .mappingStatus(record.getMappingStatus())
                .confidence(record.getConfidence())
                .stagedSkillsJson(record.getStagedSkillsJson())
                .stagedAliasesJson(record.getStagedAliasesJson())
                .diffSummaryJson(record.getDiffSummaryJson())
                .validationIssues(record.getValidationIssues())
                .reviewedBy(record.getReviewedBy())
                .reviewedAt(record.getReviewedAt())
                .createdAt(record.getCreatedAt())
                .build();
    }
}
