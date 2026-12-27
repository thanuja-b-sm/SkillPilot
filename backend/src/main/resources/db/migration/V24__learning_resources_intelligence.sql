-- ============================================================================
-- SkillPilot Migration V24: Learning Resources & Resource Intelligence (Phase 8)
-- V24__learning_resources_intelligence.sql
--
-- PURPOSE:
-- Introduces authoritative LearningResource model, normalized skill mappings,
-- task link associations, and user interaction signals (opened/saved).
-- Seeds canonical, verified real resources across the 38 golden skills.
-- ============================================================================

-- 1. CREATE LEARNING RESOURCES TABLE
CREATE TABLE learning_resources (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    url VARCHAR(500) NOT NULL UNIQUE,
    resource_type VARCHAR(30) NOT NULL,
    description TEXT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'ALL_LEVELS',
    language VARCHAR(10) NOT NULL DEFAULT 'en',
    estimated_minutes INT NULL,
    access_type VARCHAR(20) NOT NULL DEFAULT 'FREE',
    is_free BOOLEAN NULL,
    source VARCHAR(50) NOT NULL DEFAULT 'CURATED',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    last_verified_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_lr_status (status),
    INDEX idx_lr_type (resource_type)
);

-- 2. CREATE LEARNING RESOURCE SKILLS MAPPING TABLE
CREATE TABLE learning_resource_skills (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    resource_id VARCHAR(36) NOT NULL,
    skill_id VARCHAR(50) NOT NULL,
    relevance VARCHAR(20) NOT NULL DEFAULT 'PRIMARY',
    coverage VARCHAR(100) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lrs_resource FOREIGN KEY (resource_id) REFERENCES learning_resources(id) ON DELETE CASCADE,
    CONSTRAINT fk_lrs_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uq_lrs_resource_skill UNIQUE (resource_id, skill_id),
    INDEX idx_lrs_skill (skill_id)
);

-- 3. CREATE ROADMAP TASK RESOURCES MAPPING TABLE
CREATE TABLE roadmap_task_resources (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    resource_id VARCHAR(36) NOT NULL,
    relationship_type VARCHAR(20) NOT NULL DEFAULT 'PRIMARY',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rtr_task FOREIGN KEY (task_id) REFERENCES roadmap_tasks(id) ON DELETE CASCADE,
    CONSTRAINT fk_rtr_resource FOREIGN KEY (resource_id) REFERENCES learning_resources(id) ON DELETE CASCADE,
    CONSTRAINT uq_rtr_task_resource UNIQUE (task_id, resource_id),
    INDEX idx_rtr_task (task_id)
);

-- 4. CREATE USER RESOURCE INTERACTIONS TABLE
CREATE TABLE user_resource_interactions (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    resource_id VARCHAR(36) NOT NULL,
    task_id VARCHAR(36) NULL,
    interaction_type VARCHAR(20) NOT NULL,
    feedback VARCHAR(20) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_uri_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_uri_resource FOREIGN KEY (resource_id) REFERENCES learning_resources(id) ON DELETE CASCADE,
    INDEX idx_uri_user_res (user_id, resource_id)
);

-- 5. SEED CANONICAL GOLDEN LEARNING RESOURCES (REAL, VERIFIED URLs)

-- Category 1: Programming & Development
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, estimated_minutes, access_type, is_free, source, status, last_verified_at) VALUES
('res-python-tut', 'The Python Tutorial (Official Documentation)', 'Python Software Foundation', 'https://docs.python.org/3/tutorial/', 'TUTORIAL', 'Official introductory walkthrough covering Python syntax, data structures, modules, and standard library basics.', 'BEGINNER', 'en', 240, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-java-learn', 'Learn Java (Official Guide)', 'Oracle', 'https://dev.java/learn/', 'TUTORIAL', 'Comprehensive official guide to learning modern Java language features, object-oriented concepts, and APIs.', 'BEGINNER', 'en', 300, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-typescript-handbook', 'TypeScript Handbook', 'Microsoft', 'https://www.typescriptlang.org/docs/handbook/intro.html', 'DOCUMENTATION', 'Authoritative guide to TypeScript type system, interfaces, generics, and compiler options.', 'INTERMEDIATE', 'en', 180, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-react-learn', 'Quick Start & Interactive Tutorial', 'React Team', 'https://react.dev/learn', 'TUTORIAL', 'Official step-by-step tutorial introducing React state, props, hooks, and component lifecycle.', 'BEGINNER', 'en', 200, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-rest-apis-guide', 'REST API Tutorial & Principles', 'RESTful API Tutorial', 'https://restfulapi.net/', 'TUTORIAL', 'Design constraints and best practices for creating and consuming RESTful HTTP web services.', 'BEGINNER', 'en', 90, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-sysdesign-primer', 'The System Design Primer', 'Donne Martin', 'https://github.com/donnemartin/system-design-primer', 'REFERENCE', 'Open-source guide to designing scalable, highly available, and reliable distributed systems.', 'INTERMEDIATE', 'en', 480, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-dsa-geeks', 'Data Structures Reference & Implementation', 'GeeksforGeeks', 'https://www.geeksforgeeks.org/data-structures/', 'TUTORIAL', 'Structured overview of fundamental data structures including arrays, trees, heaps, and graphs.', 'ALL_LEVELS', 'en', 360, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP);

-- Category 2: Data & Analytics
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, estimated_minutes, access_type, is_free, source, status, last_verified_at) VALUES
('res-sqlbolt', 'Interactive SQL Lessons', 'SQLBolt', 'https://sqlbolt.com/', 'PRACTICE', 'Interactive browser-based tutorial teaching SQL queries, joins, aggregations, and table modifications.', 'BEGINNER', 'en', 120, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-mode-sql', 'SQL Tutorial for Data Analysis', 'Mode Analytics', 'https://mode.com/sql-tutorial/', 'TUTORIAL', 'In-depth SQL guide covering subqueries, window functions, and real-world analytical queries.', 'INTERMEDIATE', 'en', 180, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-khan-stats', 'Statistics and Probability Course', 'Khan Academy', 'https://www.khanacademy.org/math/statistics-probability', 'COURSE', 'Foundational probability, descriptive statistics, distributions, and inferential hypothesis testing.', 'BEGINNER', 'en', 600, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-realpy-data-analysis', 'Data Analysis with Python', 'Real Python', 'https://realpython.com/courses/data-analysis-python/', 'TUTORIAL', 'Practical guide to ingesting, cleaning, exploring, and summarizing data using Python.', 'INTERMEDIATE', 'en', 150, 'PAID', FALSE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-seaborn-tut', 'Statistical Data Visualization with Seaborn', 'Seaborn Developers', 'https://seaborn.pydata.org/tutorial.html', 'DOCUMENTATION', 'Official tutorial on generating effective and informative statistical graphics with Seaborn.', 'INTERMEDIATE', 'en', 120, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-google-ml-crash', 'Machine Learning Crash Course', 'Google Developers', 'https://developers.google.com/machine-learning/crash-course', 'COURSE', 'Fast-paced, practical introduction to foundational machine learning concepts using TensorFlow APIs.', 'INTERMEDIATE', 'en', 900, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-deeplearning-ai', 'Short Courses in Deep Learning', 'DeepLearning.AI', 'https://www.deeplearning.ai/short-courses/', 'COURSE', 'Focused modular courses on generative models, neural networks, and modern deep learning practices.', 'INTERMEDIATE', 'en', 120, 'FREEMIUM', NULL, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-airflow-tut', 'Apache Airflow Pipeline Tutorial', 'Apache Software Foundation', 'https://airflow.apache.org/docs/apache-airflow/stable/tutorial/index.html', 'TUTORIAL', 'Step-by-step introduction to building and scheduling resilient DAG ETL pipelines.', 'INTERMEDIATE', 'en', 90, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-azure-synapse', 'Data Warehousing Concepts', 'Microsoft Learn', 'https://learn.microsoft.com/en-us/azure/synapse-analytics/sql-data-warehouse/sql-data-warehouse-overview-what-is', 'DOCUMENTATION', 'Overview of enterprise data warehousing architecture, columnar storage, and massively parallel processing.', 'INTERMEDIATE', 'en', 60, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-powerbi-fund', 'Power BI Fundamentals', 'Microsoft Learn', 'https://learn.microsoft.com/en-us/power-bi/fundamentals/', 'DOCUMENTATION', 'Core concepts of creating interactive reports, operational dashboards, and analytical KPIs.', 'BEGINNER', 'en', 120, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-pandas-10min', '10 Minutes to Pandas', 'Pandas Documentation', 'https://pandas.pydata.org/docs/user_guide/10min.html', 'TUTORIAL', 'Essential short introduction to DataFrame manipulation, selection, filtering, and grouped operations.', 'BEGINNER', 'en', 30, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP);

-- Category 3: Cloud & Platforms
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, estimated_minutes, access_type, is_free, source, status, last_verified_at) VALUES
('res-progit-book', 'Pro Git Book (2nd Edition)', 'Scott Chacon & Ben Straub', 'https://git-scm.com/book/en/v2', 'BOOK', 'The definitive, freely available guide to Git version control, branch management, and internal plumbing.', 'ALL_LEVELS', 'en', 450, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-docker-getstarted', 'Docker Get Started Guide', 'Docker Documentation', 'https://docs.docker.com/get-started/', 'DOCUMENTATION', 'Official introductory walkthrough on containerizing applications, writing Dockerfiles, and managing images.', 'BEGINNER', 'en', 90, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-k8s-basics', 'Kubernetes Basics Interactive Tutorial', 'Kubernetes Documentation', 'https://kubernetes.io/docs/tutorials/kubernetes-basics/', 'TUTORIAL', 'Hands-on overview of cluster creation, Pod deployment, service exposure, and horizontal pod scaling.', 'INTERMEDIATE', 'en', 150, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-aws-getstarted', 'AWS Getting Started Resource Center', 'Amazon Web Services', 'https://aws.amazon.com/getting-started/', 'DOCUMENTATION', 'Official cloud documentation and architectural tutorials for deploying compute, storage, and networking on AWS.', 'BEGINNER', 'en', 180, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-linux-journey', 'Linux Journey', 'Linux Journey', 'https://linuxjourney.com/', 'TUTORIAL', 'Structured, accessible learning path covering command-line fundamentals, file permissions, and process control.', 'BEGINNER', 'en', 240, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-github-actions', 'Learn GitHub Actions', 'GitHub Docs', 'https://docs.github.com/en/actions/learn-github-actions', 'DOCUMENTATION', 'Official tutorial explaining workflow automation, CI test execution, and continuous delivery with GitHub Actions.', 'INTERMEDIATE', 'en', 90, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-terraform-tut', 'HashiCorp Terraform Tutorials', 'HashiCorp', 'https://developer.hashicorp.com/terraform/tutorials', 'TUTORIAL', 'Official hands-on labs for provisioning Infrastructure as Code across major cloud environments.', 'INTERMEDIATE', 'en', 120, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP);

-- Category 4: Cybersecurity
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, estimated_minutes, access_type, is_free, source, status, last_verified_at) VALUES
('res-cloudflare-firewall', 'What is a Firewall and Network Security?', 'Cloudflare Learning', 'https://www.cloudflare.com/learning/network-layer/what-is-a-firewall/', 'ARTICLE', 'Educational introduction to packet inspection, stateful firewalls, and modern network perimeter defense.', 'BEGINNER', 'en', 25, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-owasp-top10', 'OWASP Top 10 Web Application Security Risks', 'OWASP Foundation', 'https://owasp.org/www-project-top-ten/', 'REFERENCE', 'Standard consensus awareness document representing the most critical security vulnerabilities in modern web applications.', 'INTERMEDIATE', 'en', 120, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-elastic-siem', 'What is SIEM? (Security Information & Event Management)', 'Elastic', 'https://www.elastic.co/what-is/siem', 'ARTICLE', 'Core architectural explanation of security log collection, correlation, threat telemetry, and alert triage.', 'INTERMEDIATE', 'en', 30, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-nist-vuln', 'Vulnerability Assessment Framework', 'NIST CSRC', 'https://csrc.nist.gov/glossary/term/vulnerability_assessment', 'REFERENCE', 'Standard reference definitions and procedural guidelines for identifying and prioritizing system vulnerabilities.', 'ALL_LEVELS', 'en', 45, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-owasp-wstg', 'OWASP Web Security Testing Guide', 'OWASP Foundation', 'https://owasp.org/www-project-web-security-testing-guide/', 'REFERENCE', 'Premier cybersecurity testing guide covering penetration testing methodologies and defensive verification techniques.', 'ADVANCED', 'en', 360, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP);

-- Category 5: Design & Creative
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, estimated_minutes, access_type, is_free, source, status, last_verified_at) VALUES
('res-material3', 'Material Design 3 Guidelines', 'Google Material Design', 'https://m3.material.io/', 'REFERENCE', 'Google design system covering layout grids, accessibility standards, color palettes, and typography.', 'ALL_LEVELS', 'en', 180, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-nng-ux-research', 'UX Research Cheat Sheet', 'Nielsen Norman Group', 'https://www.nngroup.com/articles/ux-research-cheat-sheet/', 'ARTICLE', 'Authoritative summary of qualitative and quantitative UX research methodologies across product lifecycles.', 'ALL_LEVELS', 'en', 35, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-balsamiq-wireframe', 'What Are Wireframes and How to Use Them', 'Balsamiq', 'https://balsamiq.com/learn/articles/what-are-wireframes/', 'ARTICLE', 'Foundational visual design guide explaining low-fidelity wireframing and user journey planning.', 'BEGINNER', 'en', 30, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-figma-proto', 'Guide to Prototyping in Figma', 'Figma Help Center', 'https://help.figma.com/hc/en-us/articles/360040314193-Guide-to-prototyping-in-Figma', 'TUTORIAL', 'Official interactive guide to connecting frames, configuring triggers, and building realistic clickable prototypes.', 'BEGINNER', 'en', 60, 'FREE', TRUE, 'OFFICIAL_DOCS', 'ACTIVE', CURRENT_TIMESTAMP),
('res-design-systems-guide', 'Design Systems Field Guide', 'Design Systems Community', 'https://www.designsystems.com/', 'REFERENCE', 'Curated insights into building and maintaining cohesive, scalable component libraries and design tokens.', 'INTERMEDIATE', 'en', 120, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP);

-- Category 6: Professional Skills
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, estimated_minutes, access_type, is_free, source, status, last_verified_at) VALUES
('res-hbr-comm', 'How to Improve Your Professional Communication', 'Harvard Business Review', 'https://hbr.org/2013/06/how-to-improve-your-business-writing', 'ARTICLE', 'High-impact guidelines on structuring concise, clear, and audience-targeted professional communication.', 'ALL_LEVELS', 'en', 25, 'FREEMIUM', NULL, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-mindtools-problem', 'Practical Problem Solving Strategies', 'MindTools', 'https://www.mindtools.com/pages/article/newTMC_00.htm', 'ARTICLE', 'Structured frameworks for decomposing complex challenges, root-cause analysis, and decision making.', 'ALL_LEVELS', 'en', 30, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-atlassian-agile', 'Atlassian Agile Coach', 'Atlassian', 'https://www.atlassian.com/agile', 'TUTORIAL', 'Industry standard guide to Scrum, Kanban, sprint planning, and modern agile project delivery.', 'ALL_LEVELS', 'en', 180, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP),
('res-stanford-critical', 'Critical Thinking Frameworks', 'Stanford Encyclopedia of Philosophy', 'https://plato.stanford.edu/entries/critical-thinking/', 'REFERENCE', 'Comprehensive exploration of reasoning methods, evidence evaluation, and cognitive reflection.', 'ADVANCED', 'en', 90, 'FREE', TRUE, 'CURATED', 'ACTIVE', CURRENT_TIMESTAMP);


-- 6. SEED RESOURCE ↔ SKILL MAPPINGS (EXACT CANONICAL SKILL IDs)

-- Programming & Development
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance, coverage) VALUES
('lrs-01', 'res-python-tut', 'python', 'PRIMARY', 'Core syntax, data types, and standard library'),
('lrs-02', 'res-java-learn', 'java', 'PRIMARY', 'Language syntax, OOP concepts, and APIs'),
('lrs-03', 'res-typescript-handbook', 'typescript', 'PRIMARY', 'Type system, generics, and compiler configurations'),
('lrs-04', 'res-react-learn', 'react', 'PRIMARY', 'Components, hooks, props, and state management'),
('lrs-05', 'res-rest-apis-guide', 'rest-apis', 'PRIMARY', 'HTTP methods, status codes, and URI design'),
('lrs-06', 'res-sysdesign-primer', 'system-design', 'PRIMARY', 'Scalability, microservices, and distributed architecture'),
('lrs-07', 'res-dsa-geeks', 'data-structures-algorithms', 'PRIMARY', 'Core algorithmic complexity and abstract data types');

-- Data & Analytics
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance, coverage) VALUES
('lrs-08', 'res-sqlbolt', 'sql', 'PRIMARY', 'Interactive foundational querying and table syntax'),
('lrs-09', 'res-mode-sql', 'sql', 'SECONDARY', 'Intermediate and analytical SQL with window functions'),
('lrs-10', 'res-khan-stats', 'statistics', 'PRIMARY', 'Foundational probability, hypothesis testing, and distributions'),
('lrs-11', 'res-realpy-data-analysis', 'data-analysis', 'PRIMARY', 'Data exploration, cleaning, and reporting with Python'),
('lrs-12', 'res-seaborn-tut', 'data-visualization', 'PRIMARY', 'Statistical plotting, distributions, and multi-plot grids'),
('lrs-13', 'res-google-ml-crash', 'machine-learning', 'PRIMARY', 'Supervised models, gradient descent, and evaluation metrics'),
('lrs-14', 'res-deeplearning-ai', 'deep-learning', 'PRIMARY', 'Neural network architectures, transformers, and CNNs'),
('lrs-15', 'res-airflow-tut', 'etl-pipelines', 'PRIMARY', 'DAG orchestrations, data pipelines, and workflow automation'),
('lrs-16', 'res-azure-synapse', 'data-warehousing', 'PRIMARY', 'Massively parallel processing and dimensional modeling'),
('lrs-17', 'res-powerbi-fund', 'business-intelligence', 'PRIMARY', 'KPI dashboards, DAX queries, and executive visualization'),
('lrs-18', 'res-pandas-10min', 'pandas-numpy', 'PRIMARY', 'Vectorized DataFrame operations and index selection');

-- Cloud & Platforms
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance, coverage) VALUES
('lrs-19', 'res-progit-book', 'git', 'PRIMARY', 'Branching, merging, commit hygiene, and distributed remotes'),
('lrs-20', 'res-docker-getstarted', 'docker', 'PRIMARY', 'Dockerfiles, container lifecycles, and volume binding'),
('lrs-21', 'res-k8s-basics', 'kubernetes', 'PRIMARY', 'Pods, Deployments, Services, and cluster management'),
('lrs-22', 'res-aws-getstarted', 'aws', 'PRIMARY', 'Core cloud compute, S3 storage, and VPC networking'),
('lrs-23', 'res-linux-journey', 'linux', 'PRIMARY', 'Bash shell, file hierarchy, permissions, and process management'),
('lrs-24', 'res-github-actions', 'ci-cd', 'PRIMARY', 'Automated build, test, and release workflows'),
('lrs-25', 'res-terraform-tut', 'terraform', 'PRIMARY', 'Declarative Infrastructure as Code and cloud resource provisioning');

-- Cybersecurity
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance, coverage) VALUES
('lrs-26', 'res-cloudflare-firewall', 'network-security', 'PRIMARY', 'Packet filtering, firewalls, and OSI network security'),
('lrs-27', 'res-owasp-top10', 'security-fundamentals', 'PRIMARY', 'Critical web security vulnerabilities and defense posture'),
('lrs-28', 'res-elastic-siem', 'siem', 'PRIMARY', 'Security event logging, alert triage, and correlation'),
('lrs-29', 'res-nist-vuln', 'vulnerability-assessment', 'PRIMARY', 'Systematic vulnerability scanning and risk remediation'),
('lrs-30', 'res-owasp-wstg', 'penetration-testing', 'PRIMARY', 'Methodical ethical penetration testing and security review');

-- Design & Creative
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance, coverage) VALUES
('lrs-31', 'res-material3', 'ui-design', 'PRIMARY', 'Design tokens, layout grids, components, and typography'),
('lrs-32', 'res-nng-ux-research', 'ux-research', 'PRIMARY', 'User empathy, qualitative interviews, and usability testing'),
('lrs-33', 'res-balsamiq-wireframe', 'wireframing', 'PRIMARY', 'Low-fidelity architectural screen layouts and navigation flow'),
('lrs-34', 'res-figma-proto', 'prototyping', 'PRIMARY', 'Interactive prototyping, micro-interactions, and user flow demos'),
('lrs-35', 'res-design-systems-guide', 'design-systems', 'PRIMARY', 'Component libraries, design tokens, and frontend consistency');

-- Professional Skills
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance, coverage) VALUES
('lrs-36', 'res-hbr-comm', 'communication', 'PRIMARY', 'Audience-targeted written and verbal professional delivery'),
('lrs-37', 'res-mindtools-problem', 'problem-solving', 'PRIMARY', 'Structured root cause decomposition and strategic decisioning'),
('lrs-38', 'res-atlassian-agile', 'collaboration', 'PRIMARY', 'Sprint planning, Scrum ceremonies, and agile team collaboration'),
('lrs-39', 'res-stanford-critical', 'critical-thinking', 'PRIMARY', 'Deductive reasoning, bias mitigation, and analytical reflection');
