-- ============================================================================
-- SkillPilot Migration V16: Golden Development Dataset Reset (Sprint 2.5)
-- V16__golden_development_dataset_reset.sql
--
-- PURPOSE:
-- Resets the local development database master data into a small, deliberate,
-- fully connected golden dataset.
--
-- TAXONOMY & SCOPE:
-- - EXACTLY 12 Active Careers across EXACTLY 6 Career Categories
-- - EXACTLY 38 Active Skills across EXACTLY 6 Skill Categories
-- - 5-10 Skill Requirements per Career (with required_level 1-5 & is_essential)
-- - Zero orphan careers, zero orphan skills, zero orphan requirements
-- - EXACTLY 12 Active Assessment Questions measuring distinct career dimensions
-- - Valid answer options with intentional skill interest mappings
-- - Preserves user accounts table while resetting historical test master links
-- ============================================================================

-- 1. PURGE HISTORICAL TEST MASTER DATA & RELATIONSHIPS
DELETE FROM career_skill_requirements;
DELETE FROM career_typical_roles;
DELETE FROM career_prerequisites;
DELETE FROM question_skill_mappings;
DELETE FROM question_options;
DELETE FROM user_question_answers;
DELETE FROM user_target_careers;
DELETE FROM career_match_results;
DELETE FROM saved_careers;
DELETE FROM user_roadmap_milestones;
DELETE FROM user_roadmaps;
DELETE FROM user_career_interests;
DELETE FROM user_interest_domains;
DELETE FROM user_skills;
DELETE FROM questions;
DELETE FROM careers;
DELETE FROM skills;
DELETE FROM skill_categories;

-- 2. SEED AUTHORITATIVE SKILL CATEGORIES (EXACTLY 6 CATEGORIES)
INSERT INTO skill_categories (id, name, description, icon, display_order, is_active) VALUES
('cat-prog-dev', 'Programming & Development', 'Core programming languages, system architecture, API construction, and engineering patterns.', 'code', 1, TRUE),
('cat-data-analytics', 'Data & Analytics', 'Relational querying, predictive analytics, statistical modeling, data warehousing, and business intelligence.', 'database', 2, TRUE),
('cat-cloud-platforms', 'Cloud & Platforms', 'Cloud providers, containerization, orchestration, automation, CI/CD, and modern infrastructure platforms.', 'cloud', 3, TRUE),
('cat-cybersecurity', 'Cybersecurity', 'Network defense, security telemetry, vulnerability assessment, ethical penetration testing, and protection posture.', 'shield', 4, TRUE),
('cat-design-creative', 'Design & Creative', 'User experience research, interface aesthetics, wireframing, interactive prototyping, and design systems.', 'layout', 5, TRUE),
('cat-professional-skills', 'Professional Skills', 'Critical reasoning, cross-functional collaboration, problem decomposition, and stakeholder communication.', 'users', 6, TRUE);

-- 3. SEED CANONICAL ACTIVE SKILLS (EXACTLY 38 ACTIVE SKILLS)

-- Category 1: Programming & Development (7 skills)
INSERT INTO skills (id, name, category_id, description, is_active) VALUES
('python', 'Python', 'cat-prog-dev', 'General-purpose high-level programming language widely used in AI, data, and web backends.', TRUE),
('java', 'Java', 'cat-prog-dev', 'Object-oriented enterprise programming language and runtime ecosystem.', TRUE),
('typescript', 'TypeScript', 'cat-prog-dev', 'Statically typed superset of JavaScript providing robust type safety and modern syntax.', TRUE),
('react', 'React', 'cat-prog-dev', 'Declarative component-based UI library for modern web applications.', TRUE),
('rest-apis', 'REST APIs', 'cat-prog-dev', 'Design and integration of stateless RESTful HTTP service contracts and JSON payloads.', TRUE),
('system-design', 'System Design', 'cat-prog-dev', 'Architectural patterns for scalable, reliable, and maintainable distributed software systems.', TRUE),
('data-structures-algorithms', 'Data Structures & Algorithms', 'cat-prog-dev', 'Fundamental computer science data structures, algorithmic complexity, and efficient problem solving.', TRUE);

-- Category 2: Data & Analytics (10 skills)
INSERT INTO skills (id, name, category_id, description, is_active) VALUES
('sql', 'SQL', 'cat-data-analytics', 'Structured Query Language for relational database querying, schema design, and data aggregation.', TRUE),
('statistics', 'Statistics', 'cat-data-analytics', 'Mathematical probability, statistical distributions, hypothesis testing, and quantitative modeling.', TRUE),
('data-analysis', 'Data Analysis', 'cat-data-analytics', 'Exploratory data analysis, trend identification, metric calculation, and insight generation.', TRUE),
('data-visualization', 'Data Visualization', 'cat-data-analytics', 'Communicating quantitative data through effective charts, plots, and visual summaries.', TRUE),
('machine-learning', 'Machine Learning', 'cat-data-analytics', 'Supervised and unsupervised statistical machine learning algorithms and predictive modeling.', TRUE),
('deep-learning', 'Deep Learning', 'cat-data-analytics', 'Multi-layer neural networks, backpropagation, CNNs, and transformer architectures.', TRUE),
('etl-pipelines', 'ETL / Data Pipelines', 'cat-data-analytics', 'Automated data extraction, transformation, and loading pipelines for analytical ingestion.', TRUE),
('data-warehousing', 'Data Warehousing', 'cat-data-analytics', 'Dimensional data modeling, analytical schemas, and high-performance analytical storage.', TRUE),
('business-intelligence', 'Business Intelligence', 'cat-data-analytics', 'Translating operational data into executive dashboards, KPIs, and actionable strategic insights.', TRUE),
('pandas-numpy', 'Pandas / NumPy', 'cat-data-analytics', 'Vectorized numerical computation, dataframe manipulation, and data transformation in Python.', TRUE);

-- Category 3: Cloud & Platforms (7 skills)
INSERT INTO skills (id, name, category_id, description, is_active) VALUES
('git', 'Git', 'cat-cloud-platforms', 'Distributed version control, branching strategies, and collaborative code workflows.', TRUE),
('docker', 'Docker', 'cat-cloud-platforms', 'Containerization of applications and dependencies for reproducible development and execution.', TRUE),
('kubernetes', 'Kubernetes', 'cat-cloud-platforms', 'Automated deployment, scaling, and orchestration of containerized microservices.', TRUE),
('aws', 'AWS', 'cat-cloud-platforms', 'Amazon Web Services cloud architecture, managed infrastructure, and serverless compute.', TRUE),
('linux', 'Linux', 'cat-cloud-platforms', 'Operating system administration, shell scripting, POSIX tools, and environment configuration.', TRUE),
('ci-cd', 'CI/CD', 'cat-cloud-platforms', 'Continuous integration, automated testing pipelines, and declarative continuous delivery.', TRUE),
('terraform', 'Terraform', 'cat-cloud-platforms', 'Declarative Infrastructure as Code for multi-cloud resource provisioning.', TRUE);

-- Category 4: Cybersecurity (5 skills)
INSERT INTO skills (id, name, category_id, description, is_active) VALUES
('network-security', 'Network Security', 'cat-cybersecurity', 'Firewalls, secure network topology, encrypted communication protocols, and zero-trust policy.', TRUE),
('security-fundamentals', 'Security Fundamentals', 'cat-cybersecurity', 'Authentication, authorization, cryptography, least-privilege principles, and security posture.', TRUE),
('siem', 'SIEM', 'cat-cybersecurity', 'Security Information and Event Management, log analysis, threat intelligence, and alert response.', TRUE),
('vulnerability-assessment', 'Vulnerability Assessment', 'cat-cybersecurity', 'Systematic evaluation of security weaknesses, scanning, triage, and remediation planning.', TRUE),
('penetration-testing', 'Penetration Testing', 'cat-cybersecurity', 'Simulated adversary attacks to test defense controls and exploit verification.', TRUE);

-- Category 5: Design & Creative (5 skills)
INSERT INTO skills (id, name, category_id, description, is_active) VALUES
('ui-design', 'UI Design', 'cat-design-creative', 'Visual interface styling, typography, responsive layouts, color harmony, and accessibility.', TRUE),
('ux-research', 'UX Research', 'cat-design-creative', 'User empathy, qualitative interviews, usability evaluation, and persona discovery.', TRUE),
('wireframing', 'Wireframing', 'cat-design-creative', 'Low-fidelity layout sketches and structural blueprints of user flows and screens.', TRUE),
('prototyping', 'Prototyping', 'cat-design-creative', 'Interactive high-fidelity prototypes demonstrating user interactions and animation transitions.', TRUE),
('design-systems', 'Design Systems', 'cat-design-creative', 'Reusable component design tokens, style guidelines, and scalable frontend UI patterns.', TRUE);

-- Category 6: Professional Skills (4 skills)
INSERT INTO skills (id, name, category_id, description, is_active) VALUES
('communication', 'Communication', 'cat-professional-skills', 'Clear technical writing, stakeholder presentation, and cross-discipline communication.', TRUE),
('critical-thinking', 'Critical Thinking', 'cat-professional-skills', 'Objective analysis, evaluating evidence, questioning assumptions, and deductive reasoning.', TRUE),
('problem-solving', 'Problem Solving', 'cat-professional-skills', 'Algorithmic logic decomposition, systematic debugging, and root-cause analysis.', TRUE),
('collaboration', 'Collaboration', 'cat-professional-skills', 'Effective teamwork, paired development, active listening, and constructive code review.', TRUE);

-- 4. SEED CURATED ACTIVE CAREERS (EXACTLY 12 CAREERS ACROSS 6 CATEGORIES)
INSERT INTO careers (id, title, category, description, is_active) VALUES
('software-engineer', 'Software Engineer', 'Software Engineering', 'Designs, develops, tests, and maintains robust software systems, foundational data structures, and production applications.', TRUE),
('backend-developer', 'Backend Developer', 'Software Engineering', 'Architects reliable server-side microservices, high-performance REST APIs, database interactions, and backend business logic.', TRUE),
('frontend-developer', 'Frontend Developer', 'Software Engineering', 'Engineers responsive, accessible, and high-performance web user interfaces using modern TypeScript, React, and modular design systems.', TRUE),
('data-analyst', 'Data Analyst', 'Data & Analytics', 'Extracts, inspects, and models structured data to uncover statistical patterns, create visual dashboards, and deliver actionable business recommendations.', TRUE),
('data-scientist', 'Data Scientist', 'AI & Machine Learning', 'Applies statistical rigor, machine learning models, and advanced analytical algorithms to discover complex patterns and generate predictive insights.', TRUE),
('data-engineer', 'Data Engineer', 'Data & Analytics', 'Constructs scalable data pipelines, automated ETL workflows, and cloud data warehousing infrastructure to reliably deliver clean data across systems.', TRUE),
('machine-learning-engineer', 'Machine Learning Engineer', 'AI & Machine Learning', 'Bridges data science and production engineering to build, optimize, and deploy scalable machine learning and deep learning models in production.', TRUE),
('cloud-devops-engineer', 'Cloud / DevOps Engineer', 'Cloud & Infrastructure', 'Automates cloud infrastructure provisioning, container orchestration, CI/CD delivery pipelines, and reliable platform operations.', TRUE),
('cybersecurity-analyst', 'Cybersecurity Analyst', 'Cybersecurity', 'Protects enterprise systems and networks through active security monitoring, vulnerability assessment, SIEM threat detection, and defense hardening.', TRUE),
('ui-ux-designer', 'UI/UX Designer', 'Design & Creative', 'Researches user needs, crafts wireframes and interactive prototypes, and establishes consistent design systems for digital products.', TRUE),
('bi-analyst', 'Business Intelligence Analyst', 'Data & Analytics', 'Transforms enterprise data into executive dashboards, metric reporting frameworks, and strategic operational insights.', TRUE),
('ai-solutions-engineer', 'AI Solutions Engineer', 'AI & Machine Learning', 'Integrates state-of-the-art AI and deep learning models into software products, APIs, and client-facing intelligent workflows.', TRUE);

-- 5. CAREER TYPICAL ROLES
INSERT INTO career_typical_roles (career_id, role_name) VALUES
('software-engineer', 'Software Engineer'),
('software-engineer', 'Full-Stack Developer'),
('software-engineer', 'Core Systems Developer'),

('backend-developer', 'Backend Engineer'),
('backend-developer', 'API Developer'),
('backend-developer', 'Server-Side Developer'),

('frontend-developer', 'Frontend Engineer'),
('frontend-developer', 'Web Developer'),
('frontend-developer', 'UI Engineer'),

('data-analyst', 'Data Analyst'),
('data-analyst', 'Reporting Analyst'),
('data-analyst', 'Quantitative Analyst'),

('data-scientist', 'Data Scientist'),
('data-scientist', 'Statistical Modeler'),
('data-scientist', 'Applied Researcher'),

('data-engineer', 'Data Engineer'),
('data-engineer', 'Data Pipeline Developer'),
('data-engineer', 'ETL Engineer'),

('machine-learning-engineer', 'Machine Learning Engineer'),
('machine-learning-engineer', 'MLOps Specialist'),
('machine-learning-engineer', 'Applied AI Engineer'),

('cloud-devops-engineer', 'DevOps Engineer'),
('cloud-devops-engineer', 'Cloud Architect'),
('cloud-devops-engineer', 'Platform Engineer'),

('cybersecurity-analyst', 'Security Analyst'),
('cybersecurity-analyst', 'SOC Analyst'),
('cybersecurity-analyst', 'Information Security Specialist'),

('ui-ux-designer', 'Product Designer'),
('ui-ux-designer', 'UI/UX Designer'),
('ui-ux-designer', 'Interaction Designer'),

('bi-analyst', 'Business Intelligence Analyst'),
('bi-analyst', 'BI Developer'),
('bi-analyst', 'Analytics Consultant'),

('ai-solutions-engineer', 'AI Solutions Engineer'),
('ai-solutions-engineer', 'AI Systems Architect'),
('ai-solutions-engineer', 'Applied AI Developer');

-- 6. CAREER PREREQUISITES
INSERT INTO career_prerequisites (career_id, prerequisite) VALUES
('software-engineer', 'Computer science fundamentals and logic decomposition'),
('software-engineer', 'Basic proficiency in at least one modern programming language'),

('backend-developer', 'Core programming fundamentals and object-oriented design'),
('backend-developer', 'Familiarity with relational databases and HTTP concepts'),

('frontend-developer', 'HTML, CSS, and modern JavaScript basics'),
('frontend-developer', 'Understanding of browser rendering and component trees'),

('data-analyst', 'Basic statistics and spreadsheet analysis'),
('data-analyst', 'Curiosity for exploring data and discovering business patterns'),

('data-scientist', 'Probability, statistics, and linear algebra fundamentals'),
('data-scientist', 'Introductory Python programming and scientific libraries'),

('data-engineer', 'Relational database concepts and structured querying'),
('data-engineer', 'Familiarity with scripting and data transformation concepts'),

('machine-learning-engineer', 'Python programming and linear algebra/calculus fundamentals'),
('machine-learning-engineer', 'Machine learning algorithms and software development basics'),

('cloud-devops-engineer', 'Basic operating system and networking concepts'),
('cloud-devops-engineer', 'Command-line interface and version control workflows'),

('cybersecurity-analyst', 'Networking protocols (TCP/IP, DNS, HTTP) and OS basics'),
('cybersecurity-analyst', 'Understanding of information security fundamentals and ethics'),

('ui-ux-designer', 'Interest in user psychology and visual hierarchy'),
('ui-ux-designer', 'Basic familiarity with digital design concepts and wireframes'),

('bi-analyst', 'Foundational understanding of business operations and KPIs'),
('bi-analyst', 'Basic SQL querying and data reporting curiosity'),

('ai-solutions-engineer', 'Programming fundamentals and API consumption'),
('ai-solutions-engineer', 'Interest in artificial intelligence and applied problem solving');

-- 7. CAREER-SKILL REQUIREMENTS (5-10 REQUIREMENTS PER CAREER)

-- 1. Software Engineer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-swe-1', 'software-engineer', 'data-structures-algorithms', 4, TRUE),
('csr-swe-2', 'software-engineer', 'system-design', 3, TRUE),
('csr-swe-3', 'software-engineer', 'python', 3, FALSE),
('csr-swe-4', 'software-engineer', 'java', 3, FALSE),
('csr-swe-5', 'software-engineer', 'git', 4, TRUE),
('csr-swe-6', 'software-engineer', 'ci-cd', 2, FALSE),
('csr-swe-7', 'software-engineer', 'problem-solving', 4, TRUE),
('csr-swe-8', 'software-engineer', 'collaboration', 3, FALSE);

-- 2. Backend Developer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-bed-1', 'backend-developer', 'java', 4, TRUE),
('csr-bed-2', 'backend-developer', 'rest-apis', 4, TRUE),
('csr-bed-3', 'backend-developer', 'sql', 4, TRUE),
('csr-bed-4', 'backend-developer', 'system-design', 4, TRUE),
('csr-bed-5', 'backend-developer', 'docker', 3, FALSE),
('csr-bed-6', 'backend-developer', 'git', 3, FALSE),
('csr-bed-7', 'backend-developer', 'problem-solving', 4, TRUE),
('csr-bed-8', 'backend-developer', 'linux', 3, FALSE);

-- 3. Frontend Developer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-fed-1', 'frontend-developer', 'typescript', 4, TRUE),
('csr-fed-2', 'frontend-developer', 'react', 4, TRUE),
('csr-fed-3', 'frontend-developer', 'ui-design', 3, FALSE),
('csr-fed-4', 'frontend-developer', 'design-systems', 3, TRUE),
('csr-fed-5', 'frontend-developer', 'rest-apis', 3, TRUE),
('csr-fed-6', 'frontend-developer', 'git', 3, FALSE),
('csr-fed-7', 'frontend-developer', 'problem-solving', 3, FALSE),
('csr-fed-8', 'frontend-developer', 'collaboration', 3, TRUE);

-- 4. Data Analyst (7 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-da-1', 'data-analyst', 'sql', 4, TRUE),
('csr-da-2', 'data-analyst', 'data-analysis', 4, TRUE),
('csr-da-3', 'data-analyst', 'statistics', 3, TRUE),
('csr-da-4', 'data-analyst', 'data-visualization', 4, TRUE),
('csr-da-5', 'data-analyst', 'pandas-numpy', 3, FALSE),
('csr-da-6', 'data-analyst', 'critical-thinking', 4, TRUE),
('csr-da-7', 'data-analyst', 'communication', 3, FALSE);

-- 5. Data Scientist (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-ds-1', 'data-scientist', 'python', 4, TRUE),
('csr-ds-2', 'data-scientist', 'statistics', 4, TRUE),
('csr-ds-3', 'data-scientist', 'machine-learning', 4, TRUE),
('csr-ds-4', 'data-scientist', 'data-analysis', 4, TRUE),
('csr-ds-5', 'data-scientist', 'pandas-numpy', 4, TRUE),
('csr-ds-6', 'data-scientist', 'sql', 3, FALSE),
('csr-ds-7', 'data-scientist', 'data-visualization', 3, FALSE),
('csr-ds-8', 'data-scientist', 'critical-thinking', 4, TRUE);

-- 6. Data Engineer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-de-1', 'data-engineer', 'python', 4, TRUE),
('csr-de-2', 'data-engineer', 'sql', 4, TRUE),
('csr-de-3', 'data-engineer', 'etl-pipelines', 4, TRUE),
('csr-de-4', 'data-engineer', 'data-warehousing', 4, TRUE),
('csr-de-5', 'data-engineer', 'docker', 3, FALSE),
('csr-de-6', 'data-engineer', 'aws', 3, TRUE),
('csr-de-7', 'data-engineer', 'git', 3, FALSE),
('csr-de-8', 'data-engineer', 'linux', 3, FALSE);

-- 7. Machine Learning Engineer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-mle-1', 'machine-learning-engineer', 'python', 5, TRUE),
('csr-mle-2', 'machine-learning-engineer', 'machine-learning', 4, TRUE),
('csr-mle-3', 'machine-learning-engineer', 'deep-learning', 4, TRUE),
('csr-mle-4', 'machine-learning-engineer', 'pandas-numpy', 4, FALSE),
('csr-mle-5', 'machine-learning-engineer', 'docker', 3, TRUE),
('csr-mle-6', 'machine-learning-engineer', 'aws', 3, FALSE),
('csr-mle-7', 'machine-learning-engineer', 'git', 3, FALSE),
('csr-mle-8', 'machine-learning-engineer', 'problem-solving', 4, TRUE);

-- 8. Cloud / DevOps Engineer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-cde-1', 'cloud-devops-engineer', 'aws', 4, TRUE),
('csr-cde-2', 'cloud-devops-engineer', 'docker', 4, TRUE),
('csr-cde-3', 'cloud-devops-engineer', 'kubernetes', 4, TRUE),
('csr-cde-4', 'cloud-devops-engineer', 'terraform', 3, TRUE),
('csr-cde-5', 'cloud-devops-engineer', 'ci-cd', 4, TRUE),
('csr-cde-6', 'cloud-devops-engineer', 'linux', 4, TRUE),
('csr-cde-7', 'cloud-devops-engineer', 'git', 3, FALSE),
('csr-cde-8', 'cloud-devops-engineer', 'security-fundamentals', 3, FALSE);

-- 9. Cybersecurity Analyst (7 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-csa-1', 'cybersecurity-analyst', 'network-security', 4, TRUE),
('csr-csa-2', 'cybersecurity-analyst', 'security-fundamentals', 4, TRUE),
('csr-csa-3', 'cybersecurity-analyst', 'siem', 4, TRUE),
('csr-csa-4', 'cybersecurity-analyst', 'vulnerability-assessment', 4, TRUE),
('csr-csa-5', 'cybersecurity-analyst', 'penetration-testing', 3, FALSE),
('csr-csa-6', 'cybersecurity-analyst', 'linux', 3, FALSE),
('csr-csa-7', 'cybersecurity-analyst', 'critical-thinking', 4, TRUE);

-- 10. UI/UX Designer (7 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-uux-1', 'ui-ux-designer', 'ui-design', 4, TRUE),
('csr-uux-2', 'ui-ux-designer', 'ux-research', 4, TRUE),
('csr-uux-3', 'ui-ux-designer', 'wireframing', 4, TRUE),
('csr-uux-4', 'ui-ux-designer', 'prototyping', 4, TRUE),
('csr-uux-5', 'ui-ux-designer', 'design-systems', 4, TRUE),
('csr-uux-6', 'ui-ux-designer', 'communication', 3, FALSE),
('csr-uux-7', 'ui-ux-designer', 'collaboration', 3, TRUE);

-- 11. Business Intelligence Analyst (7 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-bia-1', 'bi-analyst', 'sql', 4, TRUE),
('csr-bia-2', 'bi-analyst', 'business-intelligence', 5, TRUE),
('csr-bia-3', 'bi-analyst', 'data-visualization', 4, TRUE),
('csr-bia-4', 'bi-analyst', 'data-warehousing', 3, FALSE),
('csr-bia-5', 'bi-analyst', 'communication', 4, TRUE),
('csr-bia-6', 'bi-analyst', 'critical-thinking', 3, FALSE),
('csr-bia-7', 'bi-analyst', 'collaboration', 3, FALSE);

-- 12. AI Solutions Engineer (8 requirements)
INSERT INTO career_skill_requirements (id, career_id, skill_id, required_level, is_essential) VALUES
('csr-ase-1', 'ai-solutions-engineer', 'python', 4, TRUE),
('csr-ase-2', 'ai-solutions-engineer', 'machine-learning', 3, TRUE),
('csr-ase-3', 'ai-solutions-engineer', 'deep-learning', 3, FALSE),
('csr-ase-4', 'ai-solutions-engineer', 'rest-apis', 4, TRUE),
('csr-ase-5', 'ai-solutions-engineer', 'system-design', 3, TRUE),
('csr-ase-6', 'ai-solutions-engineer', 'aws', 3, FALSE),
('csr-ase-7', 'ai-solutions-engineer', 'communication', 4, TRUE),
('csr-ase-8', 'ai-solutions-engineer', 'problem-solving', 4, TRUE);

-- 8. ASSESSMENT QUESTIONS (EXACTLY 12 QUESTIONS MEASURING DISTINCT DIMENSIONS)
INSERT INTO questions (id, section, question, description, type, display_order, is_active) VALUES
('q-1', 'Problem Solving & Analysis', 'When faced with an ambiguous, complex problem, what is your natural starting approach?', 'Measures analytical problem solving and decomposition style.', 'single', 1, TRUE),
('q-2', 'Work Style & Craft', 'Which type of tangible technical output gives you the greatest sense of accomplishment?', 'Measures technical building preferences.', 'single', 2, TRUE),
('q-3', 'Data & Insights', 'How do you prefer to interact with data in your day-to-day workflow?', 'Measures orientation toward data exploration, modeling, or reporting.', 'single', 3, TRUE),
('q-4', 'Design & Innovation', 'When evaluating a digital product or feature, what draws your focus first?', 'Measures creative and ergonomic instincts versus modular engineering.', 'single', 4, TRUE),
('q-5', 'Architecture & Systems', 'When considering how large technical systems operate, what interests you most?', 'Measures systems thinking and operational scaling orientation.', 'single', 5, TRUE),
('q-6', 'Precision & Rigor', 'In your project work, what area of precision do you prioritize most?', 'Measures attention to detail and rigor across security, stats, code, and UI.', 'single', 6, TRUE),
('q-7', 'Communication & Impact', 'How do you prefer to articulate and present your technical work?', 'Measures communication preferences with stakeholders and peers.', 'single', 7, TRUE),
('q-8', 'Team Dynamics', 'In what collaborative setting do you feel you contribute the highest value?', 'Measures collaboration dynamics and team role orientation.', 'single', 8, TRUE),
('q-9', 'Exploration & Research', 'When exploring new technologies or methods, what is your preferred approach?', 'Measures experimentation and research versus tooling validation.', 'single', 9, TRUE),
('q-10', 'Execution & Method', 'What kind of operational structure brings out your highest quality output?', 'Measures structured work preferences and process discipline.', 'single', 10, TRUE),
('q-11', 'Ownership & Direction', 'Which aspect of project ownership appeals to you most as your career grows?', 'Measures technical leadership and long-term systems vision.', 'single', 11, TRUE),
('q-12', 'Intellectual Curiosity', 'Which category of problems keeps you most engaged over the long term?', 'Measures underlying problem domain interest and cognitive motivation.', 'single', 12, TRUE);

-- 9. QUESTION ANSWER OPTIONS (4 OPTIONS PER QUESTION = 48 OPTIONS)
INSERT INTO question_options (id, question_id, option_text, display_order) VALUES
-- Q1: Analytical Problem Solving
('opt-1-1', 'q-1', 'Break it down into mathematical or logical components and analyze the underlying mechanics.', 1),
('opt-1-2', 'q-1', 'Gather qualitative context and user perspectives to understand the human problem.', 2),
('opt-1-3', 'q-1', 'Formulate testable hypotheses and run controlled experiments to validate assumptions.', 3),
('opt-1-4', 'q-1', 'Review industry benchmarks and architectural reference patterns to find proven solutions.', 4),

-- Q2: Technical Building
('opt-2-1', 'q-2', 'Building robust backend services, APIs, and scalable distributed systems.', 1),
('opt-2-2', 'q-2', 'Crafting interactive, intuitive visual interfaces that users engage with directly.', 2),
('opt-2-3', 'q-2', 'Engineering reliable automated data pipelines and data ingestion infrastructure.', 3),
('opt-2-4', 'q-2', 'Automating cloud infrastructure, CI/CD pipelines, and high-availability clusters.', 4),

-- Q3: Data Interest
('opt-3-1', 'q-3', 'Querying relational databases to uncover trends, KPIs, and executive business insights.', 1),
('opt-3-2', 'q-3', 'Training predictive models, evaluating statistical features, and tuning algorithms.', 2),
('opt-3-3', 'q-3', 'Designing schemas, optimizing storage partitions, and ensuring data consistency.', 3),
('opt-3-4', 'q-3', 'Creating rich visual dashboards and interactive charts that tell compelling stories.', 4),

-- Q4: Creativity & Design
('opt-4-1', 'q-4', 'User workflows, information architecture, wireframes, and usability testing.', 1),
('opt-4-2', 'q-4', 'Visual hierarchy, typography, design systems, and responsive polish.', 2),
('opt-4-3', 'q-4', 'Novel generative AI capabilities, model integration, and adaptive intelligence.', 3),
('opt-4-4', 'q-4', 'Clean API contracts, composable abstractions, and modular code design.', 4),

-- Q5: Systems Thinking
('opt-5-1', 'q-5', 'Ensuring high availability, automated failover, load balancing, and cloud resilience.', 1),
('opt-5-2', 'q-5', 'Hardening defense surfaces, network segregation, and threat detection mechanisms.', 2),
('opt-5-3', 'q-5', 'Optimizing query execution plans, indexes, and streaming event throughput.', 3),
('opt-5-4', 'q-5', 'Standardizing reusable components, design tokens, and frontend architecture.', 4),

-- Q6: Attention to Detail
('opt-6-1', 'q-6', 'Finding vulnerabilities, auditing access controls, and verifying security posture.', 1),
('opt-6-2', 'q-6', 'Validating data distributions, handling outliers, and ensuring statistical accuracy.', 2),
('opt-6-3', 'q-6', 'Writing clean, type-safe code, strict compiler adherence, and test coverage.', 3),
('opt-6-4', 'q-6', 'Pixel-perfect spacing, contrast accessibility, and micro-interaction states.', 4),

-- Q7: Communication
('opt-7-1', 'q-7', 'Translating complex metrics into clear executive summaries and business recommendations.', 1),
('opt-7-2', 'q-7', 'Facilitating user feedback sessions, design critiques, and prototype walkthroughs.', 2),
('opt-7-3', 'q-7', 'Writing comprehensive technical specifications, API documentation, and architecture decision records.', 3),
('opt-7-4', 'q-7', 'Producing incident post-mortems, security audit reports, and compliance briefings.', 4),

-- Q8: Collaboration
('opt-8-1', 'q-8', 'Cross-functional product squads pairing closely with designers and product managers.', 1),
('opt-8-2', 'q-8', 'Specialized engineering teams conducting asynchronous code reviews and architectural RFCs.', 2),
('opt-8-3', 'q-8', 'Incident command or security response squads triaging alerts and defending infrastructure.', 3),
('opt-8-4', 'q-8', 'Analytics consulting pods delivering strategic reports directly to business leaders.', 4),

-- Q9: Experimentation & Research
('opt-9-1', 'q-9', 'Training cutting-edge deep learning models and exploring research papers in AI.', 1),
('opt-9-2', 'q-9', 'Testing zero-day exploits, ethical penetration attacks, and defensive evasion.', 2),
('opt-9-3', 'q-9', 'Prototyping novel UI micro-interactions, animation curves, and spatial paradigms.', 3),
('opt-9-4', 'q-9', 'Benchmarking new infrastructure tooling, container runtimes, and IaC providers.', 4),

-- Q10: Structured Work Preference
('opt-10-1', 'q-10', 'Continuous integration with automated testing pipelines, linting, and Git workflows.', 1),
('opt-10-2', 'q-10', 'Strict security compliance, change management policies, and SIEM monitoring checklists.', 2),
('opt-10-3', 'q-10', 'Design tokens, shared component libraries, and structured design system governance.', 3),
('opt-10-4', 'q-10', 'Structured data catalogs, dimensional modeling conventions, and ETL pipelines.', 4),

-- Q11: Leadership & Ownership
('opt-11-1', 'q-11', 'Setting overall distributed system architecture, scalability roadmaps, and tech stacks.', 1),
('opt-11-2', 'q-11', 'Guiding product design vision, user experience philosophy, and design system direction.', 2),
('opt-11-3', 'q-11', 'Owning enterprise data strategy, governance, and business intelligence reporting.', 3),
('opt-11-4', 'q-11', 'Directing cloud infrastructure strategy, multi-region reliability, and DevOps automation.', 4),

-- Q12: Exploration & Problem Domain
('opt-12-1', 'q-12', 'Algorithm optimization, discrete data structures, and computational efficiency.', 1),
('opt-12-2', 'q-12', 'Statistical inference, causal relationships, and extracting meaning from large datasets.', 2),
('opt-12-3', 'q-12', 'Human-computer interaction, cognitive load reduction, and user journey ergonomics.', 3),
('opt-12-4', 'q-12', 'Adversarial threat analysis, system telemetry inspection, and security architecture.', 4);

-- 10. QUESTION OPTION SKILL MAPPINGS (INTENTIONAL INTEREST/PREFERENCE MAPPINGS)
-- Every active skill is mapped with high weights (3 to 5) to guarantee comprehensive coverage.
INSERT INTO question_skill_mappings (id, option_id, skill_id, weight) VALUES
-- Q1 Options
('qsm-1', 'opt-1-1', 'problem-solving', 5),
('qsm-2', 'opt-1-1', 'critical-thinking', 4),
('qsm-3', 'opt-1-1', 'data-structures-algorithms', 4),
('qsm-4', 'opt-1-2', 'ux-research', 5),
('qsm-5', 'opt-1-2', 'communication', 4),
('qsm-6', 'opt-1-3', 'statistics', 5),
('qsm-7', 'opt-1-3', 'data-analysis', 4),
('qsm-8', 'opt-1-3', 'machine-learning', 3),
('qsm-9', 'opt-1-4', 'system-design', 5),
('qsm-10', 'opt-1-4', 'security-fundamentals', 3),

-- Q2 Options
('qsm-11', 'opt-2-1', 'rest-apis', 5),
('qsm-12', 'opt-2-1', 'system-design', 5),
('qsm-13', 'opt-2-1', 'java', 4),
('qsm-14', 'opt-2-2', 'react', 5),
('qsm-15', 'opt-2-2', 'ui-design', 5),
('qsm-16', 'opt-2-2', 'typescript', 4),
('qsm-17', 'opt-2-3', 'etl-pipelines', 5),
('qsm-18', 'opt-2-3', 'data-warehousing', 5),
('qsm-19', 'opt-2-3', 'sql', 4),
('qsm-20', 'opt-2-4', 'docker', 5),
('qsm-21', 'opt-2-4', 'kubernetes', 5),
('qsm-22', 'opt-2-4', 'aws', 5),
('qsm-23', 'opt-2-4', 'terraform', 4),

-- Q3 Options
('qsm-24', 'opt-3-1', 'sql', 5),
('qsm-25', 'opt-3-1', 'business-intelligence', 5),
('qsm-26', 'opt-3-1', 'data-analysis', 4),
('qsm-27', 'opt-3-2', 'machine-learning', 5),
('qsm-28', 'opt-3-2', 'statistics', 5),
('qsm-29', 'opt-3-2', 'pandas-numpy', 4),
('qsm-30', 'opt-3-3', 'data-warehousing', 5),
('qsm-31', 'opt-3-3', 'sql', 4),
('qsm-32', 'opt-3-3', 'etl-pipelines', 4),
('qsm-33', 'opt-3-4', 'data-visualization', 5),
('qsm-34', 'opt-3-4', 'business-intelligence', 4),
('qsm-35', 'opt-3-4', 'communication', 3),

-- Q4 Options
('qsm-36', 'opt-4-1', 'ux-research', 5),
('qsm-37', 'opt-4-1', 'wireframing', 5),
('qsm-38', 'opt-4-1', 'prototyping', 4),
('qsm-39', 'opt-4-2', 'ui-design', 5),
('qsm-40', 'opt-4-2', 'design-systems', 5),
('qsm-41', 'opt-4-2', 'prototyping', 4),
('qsm-42', 'opt-4-3', 'deep-learning', 5),
('qsm-43', 'opt-4-3', 'machine-learning', 4),
('qsm-44', 'opt-4-3', 'python', 4),
('qsm-45', 'opt-4-4', 'rest-apis', 5),
('qsm-46', 'opt-4-4', 'system-design', 4),
('qsm-47', 'opt-4-4', 'data-structures-algorithms', 3),

-- Q5 Options
('qsm-48', 'opt-5-1', 'system-design', 5),
('qsm-49', 'opt-5-1', 'aws', 5),
('qsm-50', 'opt-5-1', 'ci-cd', 4),
('qsm-51', 'opt-5-2', 'network-security', 5),
('qsm-52', 'opt-5-2', 'security-fundamentals', 5),
('qsm-53', 'opt-5-2', 'siem', 4),
('qsm-54', 'opt-5-3', 'sql', 5),
('qsm-55', 'opt-5-3', 'etl-pipelines', 4),
('qsm-56', 'opt-5-3', 'linux', 3),
('qsm-57', 'opt-5-4', 'design-systems', 5),
('qsm-58', 'opt-5-4', 'react', 4),
('qsm-59', 'opt-5-4', 'typescript', 3),

-- Q6 Options
('qsm-60', 'opt-6-1', 'vulnerability-assessment', 5),
('qsm-61', 'opt-6-1', 'penetration-testing', 5),
('qsm-62', 'opt-6-1', 'security-fundamentals', 4),
('qsm-63', 'opt-6-2', 'statistics', 5),
('qsm-64', 'opt-6-2', 'data-analysis', 5),
('qsm-65', 'opt-6-2', 'pandas-numpy', 4),
('qsm-66', 'opt-6-3', 'typescript', 5),
('qsm-67', 'opt-6-3', 'java', 4),
('qsm-68', 'opt-6-3', 'git', 4),
('qsm-69', 'opt-6-4', 'ui-design', 5),
('qsm-70', 'opt-6-4', 'wireframing', 4),
('qsm-71', 'opt-6-4', 'design-systems', 4),

-- Q7 Options
('qsm-72', 'opt-7-1', 'communication', 5),
('qsm-73', 'opt-7-1', 'business-intelligence', 4),
('qsm-74', 'opt-7-1', 'critical-thinking', 4),
('qsm-75', 'opt-7-2', 'communication', 5),
('qsm-76', 'opt-7-2', 'ux-research', 4),
('qsm-77', 'opt-7-2', 'prototyping', 4),
('qsm-78', 'opt-7-3', 'communication', 5),
('qsm-79', 'opt-7-3', 'system-design', 4),
('qsm-80', 'opt-7-3', 'rest-apis', 3),
('qsm-81', 'opt-7-4', 'communication', 5),
('qsm-82', 'opt-7-4', 'network-security', 4),
('qsm-83', 'opt-7-4', 'vulnerability-assessment', 4),

-- Q8 Options
('qsm-84', 'opt-8-1', 'collaboration', 5),
('qsm-85', 'opt-8-1', 'react', 3),
('qsm-86', 'opt-8-1', 'ui-design', 3),
('qsm-87', 'opt-8-2', 'collaboration', 5),
('qsm-88', 'opt-8-2', 'git', 4),
('qsm-89', 'opt-8-2', 'java', 3),
('qsm-90', 'opt-8-3', 'collaboration', 5),
('qsm-91', 'opt-8-3', 'siem', 4),
('qsm-92', 'opt-8-3', 'linux', 3),
('qsm-93', 'opt-8-4', 'collaboration', 5),
('qsm-94', 'opt-8-4', 'business-intelligence', 4),
('qsm-95', 'opt-8-4', 'data-analysis', 4),

-- Q9 Options
('qsm-96', 'opt-9-1', 'deep-learning', 5),
('qsm-97', 'opt-9-1', 'machine-learning', 5),
('qsm-98', 'opt-9-1', 'python', 4),
('qsm-99', 'opt-9-2', 'penetration-testing', 5),
('qsm-100', 'opt-9-2', 'vulnerability-assessment', 4),
('qsm-101', 'opt-9-2', 'network-security', 4),
('qsm-102', 'opt-9-3', 'prototyping', 5),
('qsm-103', 'opt-9-3', 'wireframing', 4),
('qsm-104', 'opt-9-3', 'ui-design', 4),
('qsm-105', 'opt-9-4', 'terraform', 5),
('qsm-106', 'opt-9-4', 'kubernetes', 5),
('qsm-107', 'opt-9-4', 'docker', 4),

-- Q10 Options
('qsm-108', 'opt-10-1', 'ci-cd', 5),
('qsm-109', 'opt-10-1', 'git', 5),
('qsm-110', 'opt-10-1', 'docker', 4),
('qsm-111', 'opt-10-2', 'security-fundamentals', 5),
('qsm-112', 'opt-10-2', 'siem', 4),
('qsm-113', 'opt-10-2', 'critical-thinking', 3),
('qsm-114', 'opt-10-3', 'design-systems', 5),
('qsm-115', 'opt-10-3', 'ui-design', 4),
('qsm-116', 'opt-10-3', 'react', 3),
('qsm-117', 'opt-10-4', 'data-warehousing', 5),
('qsm-118', 'opt-10-4', 'etl-pipelines', 5),
('qsm-119', 'opt-10-4', 'sql', 4),

-- Q11 Options
('qsm-120', 'opt-11-1', 'system-design', 5),
('qsm-121', 'opt-11-1', 'problem-solving', 4),
('qsm-122', 'opt-11-1', 'rest-apis', 3),
('qsm-123', 'opt-11-2', 'ux-research', 5),
('qsm-124', 'opt-11-2', 'ui-design', 5),
('qsm-125', 'opt-11-2', 'design-systems', 4),
('qsm-126', 'opt-11-3', 'business-intelligence', 5),
('qsm-127', 'opt-11-3', 'data-analysis', 4),
('qsm-128', 'opt-11-3', 'data-warehousing', 4),
('qsm-129', 'opt-11-4', 'aws', 5),
('qsm-130', 'opt-11-4', 'kubernetes', 4),
('qsm-131', 'opt-11-4', 'terraform', 4),

-- Q12 Options
('qsm-132', 'opt-12-1', 'data-structures-algorithms', 5),
('qsm-133', 'opt-12-1', 'problem-solving', 5),
('qsm-134', 'opt-12-1', 'python', 4),
('qsm-135', 'opt-12-2', 'statistics', 5),
('qsm-136', 'opt-12-2', 'data-analysis', 5),
('qsm-137', 'opt-12-2', 'pandas-numpy', 4),
('qsm-138', 'opt-12-3', 'ux-research', 5),
('qsm-139', 'opt-12-3', 'wireframing', 4),
('qsm-140', 'opt-12-3', 'ui-design', 4),
('qsm-141', 'opt-12-4', 'network-security', 5),
('qsm-142', 'opt-12-4', 'vulnerability-assessment', 5),
('qsm-143', 'opt-12-4', 'siem', 4);
