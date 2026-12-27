# Admin Navigation Architecture (Major Update 2)

SkillPilot's 14 administrator workspaces are organized into **4 collapsible, keyboard-accessible navigation groups** inside `AdminShell.tsx`.

## Group Mapping

| Group | Workspace Key | Label | Deep Link | Purpose |
|---|---|---|---|---|
| **Catalog** | `careers` | Careers & Roles | `/admin?workspace=careers` | Manage occupations, skill requirements, education & orientation profiles |
| **Catalog** | `skills` | Skills & Taxonomy | `/admin?workspace=skills` | Manage skills, categories, and prerequisite DAG relationships |
| **Catalog** | `assessment` | Assessments | `/admin?workspace=assessment` | Manage questionnaire sections, options, and skill mappings |
| **Catalog** | `resources` | Learning Resources | `/admin?workspace=resources` | Curate and verify learning resources mapped to skill gaps |
| **Data** | `ingestion` | Data Ingestion & Releases | `/admin?workspace=ingestion` | Active O*NET & DCS source health, preview/stage/review/publish |
| **Data** | `integrity` | Dataset Integrity | `/admin?workspace=integrity` | Validate catalog consistency and dataset readiness |
| **Operations** | `overview` | Platform Overview | `/admin?workspace=overview` | Live health, database safety, backup state, open queues |
| **Operations** | `users` | User Directory | `/admin?workspace=users` | Account search, inspection, status & role management |
| **Operations** | `support` | Support Queue | `/admin?workspace=support` | Ticket triage, replies, status transitions |
| **Operations** | `operations` | Database, Backup & Ops | `/admin?workspace=operations` | Migration safety, native backups, restore verification, maintenance, errors |
| **Operations** | `audit` | Audit Trail | `/admin?workspace=audit` | Immutable ledger of sensitive administrative actions |
| **Intelligence** | `analytics` | Product Analytics | `/admin?workspace=analytics` | Usage funnels, engagement, and telemetry |
| **Intelligence** | `matching` | Matching Engine | `/admin?workspace=matching` | Deterministic career matching config governance |
| **Intelligence** | `ai` | AI Experience | `/admin?workspace=ai` | AI provider configuration, guardrails, and fallback telemetry |

## Design Guarantees

- **No static fake counts:** Badges reflect live API state (`careers.length`, `skills.length`, `questions.length`, `openTicketsCount`, `unresolvedErrorsCount`).
- **Deep linking & history:** Selected workspace is synchronized to `?workspace=<key>` via `history.replaceState` and `popstate`.
- **Responsive layout:** Desktop collapsible sidebar + mobile slide-over drawer with identical 4-group hierarchy.
- **Lazy loading:** Every workspace is loaded via `React.lazy()` and `<Suspense>` to minimize initial bundle size.
- **Backend authorization:** Frontend guards improve UX only; all `/api/admin/**` routes enforce `ROLE_ADMIN` on the backend.
