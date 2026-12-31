# SkillPilot — Career-to-Roadmap Integration Contract (Design Only)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Interface contract only — **roadmap redesign is explicitly deferred**.

---

## 1. Boundary Principle

| Career Guidance Module Owns | Future Roadmap Module Owns |
|---|---|
| Assessment instruments, attempts, responses | Learning-resource selection & ranking |
| Student competency & evidence records | Course/module sequencing & scheduling |
| ICT occupational catalogue & crosswalks | Phase/milestone/task generation |
| Career Suitability & Current Career Readiness scores | Weekly capacity planning, task completion, notes, skip/defer |
| Prioritized competency gaps (current vs. required level) | Progress tracking & adaptive replanning |

The career module must **never** take on course selection, learning-resource management, milestone scheduling, or roadmap progress tracking.

---

## 2. Read-Only Contract Consumed by Future Roadmap Module

```json
{
  "userId": "uuid",
  "targetCareerId": "cloud-devops-engineer",
  "goalOrigin": "STUDENT_SELECTED",
  "algorithmVersion": "dual-v1.0",
  "occupationalDataVersion": "ONET-31.1",
  "suitability": { "score": 82.4, "confidence": "HIGH" },
  "readiness": { "score": 41.0, "confidence": "MEDIUM" },
  "competencyGaps": [
    {
      "skillId": "kubernetes",
      "skillName": "Kubernetes",
      "isEssential": true,
      "currentLevel": null,
      "targetLevel": 3,
      "evidenceStatus": "UNASSESSED",
      "evidenceSource": null,
      "priorityRank": 1
    }
  ]
}
```

### Required Invariants
- **`careerId` stability:** Existing career IDs (`software-engineer`, `data-analyst`, etc.) remain stable across catalogue expansion so saved `user_target_careers` and existing `roadmaps` never orphan.
- **Unassessed ≠ zero:** `currentLevel: null` with `evidenceStatus: "UNASSESSED"` must remain distinguishable from explicit `currentLevel: 0`.
- **Snapshot versioning:** Every roadmap stores the `algorithmVersion`, `occupationalDataVersion`, and `gapSnapshotJson` used at generation time so staleness detection remains deterministic and auditable.
- **Resource interaction boundary preserved:** Marking a learning resource `OPENED`/`SAVED` never mutates skill proficiency or task completion.

---

## 3. Existing Roadmap Dependencies Requiring Later Redesign

Inspected in `backend/src/main/java/com/skillpilot/service/RoadmapService.java` and `SkillGapService.java`:
- `RoadmapService` calls `userTargetCareerRepository.findByUserId(userId)` and `skillGapService.getSkillGapForTargetCareer(userId)` across **8 methods** (lines `105, 131, 253, 262, 275, 401, 504, 551, 630, 642, 648, 711, 1025`).
- `isGapSnapshotStale(...)` (line `1229`) and `buildCurrentGapSnapshot(...)` (line `1258`) serialize `SkillGapAnalysisResponse` — future v2 roadmap should consume the versioned contract above rather than coupling directly to V5 DTO shapes.
- `roadmap_task_resources` currently has `0` rows in `skillpilot_e2e` (all `39` learning resources resolve via skill-level fallback in `LearningResourceService.java:140-156`).
