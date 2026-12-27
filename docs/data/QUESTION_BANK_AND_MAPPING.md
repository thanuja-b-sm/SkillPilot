# Question Bank and Mapping Inventory

Last reviewed: 2026-12-27. Read-only query of `skillpilot_e2e` at Flyway V33; same active seeds are defined in `V16__golden_development_dataset_reset.sql`. No user responses were read. The option-to-skill table is database-backed/admin-editable, while runtime matching uses a separate static option-to-orientation map.

| Question | Section | Question text | Type | Option ID / text | Seed skill mappings (weight) |
|---|---|---|---|---|---|
| q-1 | Problem Solving & Analysis | When faced with an ambiguous, complex problem, what is your natural starting approach? | single | `opt-1-1` — Break it down into mathematical or logical components and analyze the underlying mechanics. | Critical Thinking [4]; Data Structures & Algorithms [4]; Problem Solving [5] |
| q-1 | Problem Solving & Analysis | When faced with an ambiguous, complex problem, what is your natural starting approach? | single | `opt-1-2` — Gather qualitative context and user perspectives to understand the human problem. | Communication [4]; UX Research [5] |
| q-1 | Problem Solving & Analysis | When faced with an ambiguous, complex problem, what is your natural starting approach? | single | `opt-1-3` — Formulate testable hypotheses and run controlled experiments to validate assumptions. | Data Analysis [4]; Machine Learning [3]; Statistics [5] |
| q-1 | Problem Solving & Analysis | When faced with an ambiguous, complex problem, what is your natural starting approach? | single | `opt-1-4` — Review industry benchmarks and architectural reference patterns to find proven solutions. | Security Fundamentals [3]; System Design [5] |
| q-2 | Work Style & Craft | Which type of tangible technical output gives you the greatest sense of accomplishment? | single | `opt-2-1` — Building robust backend services, APIs, and scalable distributed systems. | Java [4]; REST APIs [5]; System Design [5] |
| q-2 | Work Style & Craft | Which type of tangible technical output gives you the greatest sense of accomplishment? | single | `opt-2-2` — Crafting interactive, intuitive visual interfaces that users engage with directly. | React [5]; TypeScript [4]; UI Design [5] |
| q-2 | Work Style & Craft | Which type of tangible technical output gives you the greatest sense of accomplishment? | single | `opt-2-3` — Engineering reliable automated data pipelines and data ingestion infrastructure. | Data Warehousing [5]; ETL / Data Pipelines [5]; SQL [4] |
| q-2 | Work Style & Craft | Which type of tangible technical output gives you the greatest sense of accomplishment? | single | `opt-2-4` — Automating cloud infrastructure, CI/CD pipelines, and high-availability clusters. | AWS [5]; Docker [5]; Kubernetes [5]; Terraform [4] |
| q-3 | Data & Insights | How do you prefer to interact with data in your day-to-day workflow? | single | `opt-3-1` — Querying relational databases to uncover trends, KPIs, and executive business insights. | Business Intelligence [5]; Data Analysis [4]; SQL [5] |
| q-3 | Data & Insights | How do you prefer to interact with data in your day-to-day workflow? | single | `opt-3-2` — Training predictive models, evaluating statistical features, and tuning algorithms. | Machine Learning [5]; Pandas / NumPy [4]; Statistics [5] |
| q-3 | Data & Insights | How do you prefer to interact with data in your day-to-day workflow? | single | `opt-3-3` — Designing schemas, optimizing storage partitions, and ensuring data consistency. | Data Warehousing [5]; ETL / Data Pipelines [4]; SQL [4] |
| q-3 | Data & Insights | How do you prefer to interact with data in your day-to-day workflow? | single | `opt-3-4` — Creating rich visual dashboards and interactive charts that tell compelling stories. | Business Intelligence [4]; Communication [3]; Data Visualization [5] |
| q-4 | Design & Innovation | When evaluating a digital product or feature, what draws your focus first? | single | `opt-4-1` — User workflows, information architecture, wireframes, and usability testing. | Prototyping [4]; UX Research [5]; Wireframing [5] |
| q-4 | Design & Innovation | When evaluating a digital product or feature, what draws your focus first? | single | `opt-4-2` — Visual hierarchy, typography, design systems, and responsive polish. | Design Systems [5]; Prototyping [4]; UI Design [5] |
| q-4 | Design & Innovation | When evaluating a digital product or feature, what draws your focus first? | single | `opt-4-3` — Novel generative AI capabilities, model integration, and adaptive intelligence. | Deep Learning [5]; Machine Learning [4]; Python [4] |
| q-4 | Design & Innovation | When evaluating a digital product or feature, what draws your focus first? | single | `opt-4-4` — Clean API contracts, composable abstractions, and modular code design. | Data Structures & Algorithms [3]; REST APIs [5]; System Design [4] |
| q-5 | Architecture & Systems | When considering how large technical systems operate, what interests you most? | single | `opt-5-1` — Ensuring high availability, automated failover, load balancing, and cloud resilience. | AWS [5]; CI/CD [4]; System Design [5] |
| q-5 | Architecture & Systems | When considering how large technical systems operate, what interests you most? | single | `opt-5-2` — Hardening defense surfaces, network segregation, and threat detection mechanisms. | Network Security [5]; Security Fundamentals [5]; SIEM [4] |
| q-5 | Architecture & Systems | When considering how large technical systems operate, what interests you most? | single | `opt-5-3` — Optimizing query execution plans, indexes, and streaming event throughput. | ETL / Data Pipelines [4]; Linux [3]; SQL [5] |
| q-5 | Architecture & Systems | When considering how large technical systems operate, what interests you most? | single | `opt-5-4` — Standardizing reusable components, design tokens, and frontend architecture. | Design Systems [5]; React [4]; TypeScript [3] |
| q-6 | Precision & Rigor | In your project work, what area of precision do you prioritize most? | single | `opt-6-1` — Finding vulnerabilities, auditing access controls, and verifying security posture. | Penetration Testing [5]; Security Fundamentals [4]; Vulnerability Assessment [5] |
| q-6 | Precision & Rigor | In your project work, what area of precision do you prioritize most? | single | `opt-6-2` — Validating data distributions, handling outliers, and ensuring statistical accuracy. | Data Analysis [5]; Pandas / NumPy [4]; Statistics [5] |
| q-6 | Precision & Rigor | In your project work, what area of precision do you prioritize most? | single | `opt-6-3` — Writing clean, type-safe code, strict compiler adherence, and test coverage. | Git [4]; Java [4]; TypeScript [5] |
| q-6 | Precision & Rigor | In your project work, what area of precision do you prioritize most? | single | `opt-6-4` — Pixel-perfect spacing, contrast accessibility, and micro-interaction states. | Design Systems [4]; UI Design [5]; Wireframing [4] |
| q-7 | Communication & Impact | How do you prefer to articulate and present your technical work? | single | `opt-7-1` — Translating complex metrics into clear executive summaries and business recommendations. | Business Intelligence [4]; Communication [5]; Critical Thinking [4] |
| q-7 | Communication & Impact | How do you prefer to articulate and present your technical work? | single | `opt-7-2` — Facilitating user feedback sessions, design critiques, and prototype walkthroughs. | Communication [5]; Prototyping [4]; UX Research [4] |
| q-7 | Communication & Impact | How do you prefer to articulate and present your technical work? | single | `opt-7-3` — Writing comprehensive technical specifications, API documentation, and architecture decision records. | Communication [5]; REST APIs [3]; System Design [4] |
| q-7 | Communication & Impact | How do you prefer to articulate and present your technical work? | single | `opt-7-4` — Producing incident post-mortems, security audit reports, and compliance briefings. | Communication [5]; Network Security [4]; Vulnerability Assessment [4] |
| q-8 | Team Dynamics | In what collaborative setting do you feel you contribute the highest value? | single | `opt-8-1` — Cross-functional product squads pairing closely with designers and product managers. | Collaboration [5]; React [3]; UI Design [3] |
| q-8 | Team Dynamics | In what collaborative setting do you feel you contribute the highest value? | single | `opt-8-2` — Specialized engineering teams conducting asynchronous code reviews and architectural RFCs. | Collaboration [5]; Git [4]; Java [3] |
| q-8 | Team Dynamics | In what collaborative setting do you feel you contribute the highest value? | single | `opt-8-3` — Incident command or security response squads triaging alerts and defending infrastructure. | Collaboration [5]; Linux [3]; SIEM [4] |
| q-8 | Team Dynamics | In what collaborative setting do you feel you contribute the highest value? | single | `opt-8-4` — Analytics consulting pods delivering strategic reports directly to business leaders. | Business Intelligence [4]; Collaboration [5]; Data Analysis [4] |
| q-9 | Exploration & Research | When exploring new technologies or methods, what is your preferred approach? | single | `opt-9-1` — Training cutting-edge deep learning models and exploring research papers in AI. | Deep Learning [5]; Machine Learning [5]; Python [4] |
| q-9 | Exploration & Research | When exploring new technologies or methods, what is your preferred approach? | single | `opt-9-2` — Testing zero-day exploits, ethical penetration attacks, and defensive evasion. | Network Security [4]; Penetration Testing [5]; Vulnerability Assessment [4] |
| q-9 | Exploration & Research | When exploring new technologies or methods, what is your preferred approach? | single | `opt-9-3` — Prototyping novel UI micro-interactions, animation curves, and spatial paradigms. | Prototyping [5]; UI Design [4]; Wireframing [4] |
| q-9 | Exploration & Research | When exploring new technologies or methods, what is your preferred approach? | single | `opt-9-4` — Benchmarking new infrastructure tooling, container runtimes, and IaC providers. | Docker [4]; Kubernetes [5]; Terraform [5] |
| q-10 | Execution & Method | What kind of operational structure brings out your highest quality output? | single | `opt-10-1` — Continuous integration with automated testing pipelines, linting, and Git workflows. | CI/CD [5]; Docker [4]; Git [5] |
| q-10 | Execution & Method | What kind of operational structure brings out your highest quality output? | single | `opt-10-2` — Strict security compliance, change management policies, and SIEM monitoring checklists. | Critical Thinking [3]; Security Fundamentals [5]; SIEM [4] |
| q-10 | Execution & Method | What kind of operational structure brings out your highest quality output? | single | `opt-10-3` — Design tokens, shared component libraries, and structured design system governance. | Design Systems [5]; React [3]; UI Design [4] |
| q-10 | Execution & Method | What kind of operational structure brings out your highest quality output? | single | `opt-10-4` — Structured data catalogs, dimensional modeling conventions, and ETL pipelines. | Data Warehousing [5]; ETL / Data Pipelines [5]; SQL [4] |
| q-11 | Ownership & Direction | Which aspect of project ownership appeals to you most as your career grows? | single | `opt-11-1` — Setting overall distributed system architecture, scalability roadmaps, and tech stacks. | Problem Solving [4]; REST APIs [3]; System Design [5] |
| q-11 | Ownership & Direction | Which aspect of project ownership appeals to you most as your career grows? | single | `opt-11-2` — Guiding product design vision, user experience philosophy, and design system direction. | Design Systems [4]; UI Design [5]; UX Research [5] |
| q-11 | Ownership & Direction | Which aspect of project ownership appeals to you most as your career grows? | single | `opt-11-3` — Owning enterprise data strategy, governance, and business intelligence reporting. | Business Intelligence [5]; Data Analysis [4]; Data Warehousing [4] |
| q-11 | Ownership & Direction | Which aspect of project ownership appeals to you most as your career grows? | single | `opt-11-4` — Directing cloud infrastructure strategy, multi-region reliability, and DevOps automation. | AWS [5]; Kubernetes [4]; Terraform [4] |
| q-12 | Intellectual Curiosity | Which category of problems keeps you most engaged over the long term? | single | `opt-12-1` — Algorithm optimization, discrete data structures, and computational efficiency. | Data Structures & Algorithms [5]; Problem Solving [5]; Python [4] |
| q-12 | Intellectual Curiosity | Which category of problems keeps you most engaged over the long term? | single | `opt-12-2` — Statistical inference, causal relationships, and extracting meaning from large datasets. | Data Analysis [5]; Pandas / NumPy [4]; Statistics [5] |
| q-12 | Intellectual Curiosity | Which category of problems keeps you most engaged over the long term? | single | `opt-12-3` — Human-computer interaction, cognitive load reduction, and user journey ergonomics. | UI Design [4]; UX Research [5]; Wireframing [4] |
| q-12 | Intellectual Curiosity | Which category of problems keeps you most engaged over the long term? | single | `opt-12-4` — Adversarial threat analysis, system telemetry inspection, and security architecture. | Network Security [5]; SIEM [4]; Vulnerability Assessment [5] |

## Scoring and relationship interpretation

- All 12 active questions are seeded as `single`; four options each. `QuestionnaireService.saveUserAnswers` validates IDs and question-option ownership, but it accepts a list and does not enforce exactly one selected option for a `single` question.
- The 143 mapping rows above are **interest/intent mappings**, not verified competency tests. The `weight` values are persisted and shown in admin; no current matching service reads `QuestionSkillMapping` to create/adjust user skill levels.
- `CareerEvidenceService` maps option IDs `opt-N-M` to orientation dimensions in Java and counts selected-option hits. `CareerDiscoveryService` passes orientation scores to V5. The static mapping and DB mappings can disagree without a data-integrity failure.
- Career relationships are then indirect: each career has `career_skill_requirements` consumed by skill fit/readiness, and `career_orientation_profiles` consumed by orientation fit. No direct question-to-career match is computed from the table above.
- Update question/options requires a versioned orientation/skill mapping audit and API validation; historical answer interpretation should retain the question/mapping version used for a recommendation.

## Static runtime orientation mapping

`CareerEvidenceService.OPTION_ORIENTATION_MAP` maps selected option IDs to these dimensions. This mapping is independent of the database skill mappings above.

| Question | Option 1 | Option 2 | Option 3 | Option 4 |
|---|---|---|---|---|
| q-1 | ANALYTICAL | PEOPLE | EXPLORATORY + ANALYTICAL | STRUCTURED_EXECUTION |
| q-2 | SYSTEMS | CREATIVE | SYSTEMS + ANALYTICAL | SYSTEMS |
| q-3 | ANALYTICAL | ANALYTICAL | SYSTEMS | CREATIVE |
| q-4 | PEOPLE + CREATIVE | CREATIVE | EXPLORATORY | SYSTEMS |
| q-5 | SYSTEMS | SYSTEMS | SYSTEMS | CREATIVE |
| q-6 | STRUCTURED_EXECUTION | ANALYTICAL | STRUCTURED_EXECUTION | CREATIVE |
| q-7 | ANALYTICAL + PEOPLE | PEOPLE | STRUCTURED_EXECUTION | STRUCTURED_EXECUTION |
| q-8 | PEOPLE | SYSTEMS | SYSTEMS | ANALYTICAL |
| q-9 | EXPLORATORY | EXPLORATORY | CREATIVE + EXPLORATORY | SYSTEMS |
| q-10 | STRUCTURED_EXECUTION | STRUCTURED_EXECUTION | STRUCTURED_EXECUTION + CREATIVE | STRUCTURED_EXECUTION + ANALYTICAL |
| q-11 | LEADERSHIP_OWNERSHIP | LEADERSHIP_OWNERSHIP + CREATIVE | LEADERSHIP_OWNERSHIP + ANALYTICAL | LEADERSHIP_OWNERSHIP + SYSTEMS |
| q-12 | ANALYTICAL | ANALYTICAL | CREATIVE + PEOPLE | SYSTEMS |

The score uses hit count / count of distinct mapped question IDs for a dimension, capped to 100. Selecting an option that maps to multiple dimensions adds one hit to each. Since request validation accepts a list even for single-choice questions, selecting multiple options can exceed intended one-hit-per-question semantics. Question IDs with no current runtime option mapping and future admin-created option IDs contribute no orientation hit.
