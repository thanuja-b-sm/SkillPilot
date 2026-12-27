-- SkillPilot Migration V15: Relational Skill Master Data Categorization
-- V15__add_skill_categories_and_categorize_skills.sql

-- 1. CREATE SKILL CATEGORIES TABLE
CREATE TABLE skill_categories (
    id VARCHAR(64) NOT NULL,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    icon VARCHAR(50),
    display_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

-- 2. INSERT INITIAL TAXONOMY CATEGORIES
INSERT INTO skill_categories (id, name, description, icon, display_order, is_active) VALUES
('cat-prog-dev', 'Programming & Development', 'Core software engineering, algorithms, frontend, backend, mobile, and system programming competencies.', 'code', 1, TRUE),
('cat-data-analytics', 'Data & Analytics', 'Data engineering, machine learning, statistical modeling, database architecture, and analytics.', 'database', 2, TRUE),
('cat-tools-platforms', 'Tools & Platforms', 'Cloud platforms, DevOps tooling, CI/CD pipelines, container orchestration, and specialized software.', 'terminal', 3, TRUE),
('cat-business-finance', 'Business & Finance', 'Financial modeling, corporate accounting, market analysis, procurement, and commercial strategy.', 'trending-up', 4, TRUE),
('cat-domain-knowledge', 'Domain Knowledge', 'Specialized industry disciplines including Healthcare, Clean Energy, Engineering design, and Regulatory compliance.', 'book-open', 5, TRUE),
('cat-comm-soft-skills', 'Communication & Soft Skills', 'Interpersonal communication, critical problem solving, adaptability, copywriting, and negotiation.', 'message-square', 6, TRUE),
('cat-mgmt-leadership', 'Management & Leadership', 'Agile product management, team leadership, project risk planning, and organizational strategy.', 'users', 7, TRUE);

-- 3. ADD CATEGORY_ID TO SKILLS
ALTER TABLE skills ADD COLUMN category_id VARCHAR(64);
ALTER TABLE skills ADD CONSTRAINT fk_skills_category FOREIGN KEY (category_id) REFERENCES skill_categories(id) ON DELETE RESTRICT;

-- 4. ASSIGN EVERY SKILL TO ITS PRIMARY CATEGORY

-- Category 1: Programming & Development
UPDATE skills SET category_id = 'cat-prog-dev' WHERE id IN (
    'python',
    'typescript',
    'react',
    'system-design',
    'java-spring',
    'csharp-dotnet',
    'csharp-dotnet-core',
    'aspnet-microservices',
    'go-lang',
    'cplusplus',
    'graphql-api',
    'microservices-arch',
    'react-native',
    'flutter-dart',
    'ios-swift',
    'android-kotlin',
    'rust-systems-lang',
    'elixir-phoenix',
    'solidity-smart-contracts',
    'webassembly-wasm',
    'robotics-ros2'
);

-- Category 2: Data & Analytics
UPDATE skills SET category_id = 'cat-data-analytics' WHERE id IN (
    'machine-learning',
    'sql-db',
    'data-analytics',
    'deep-learning',
    'python-pandas-numpy',
    'sql-advanced',
    'apache-spark',
    'nlp-spacy-huggingface',
    'computer-vision',
    'data-governance',
    'vector-db-pinecone',
    'rag-architecture',
    'langchain-agentic',
    'ml-feature-store',
    'spark-streaming',
    'tableau-dax',
    'data-mesh-architecture',
    'biostatistical-analysis'
);

-- Category 3: Tools & Platforms
UPDATE skills SET category_id = 'cat-tools-platforms' WHERE id IN (
    'cloud-aws',
    'docker-k8s',
    'git',
    'devops',
    'figma-ui',
    'figma-prototyping',
    'kafka-rabbitmq',
    'redis-caching',
    'testing-jest-cypress',
    'backend-testing-junit',
    'azure-cloud',
    'gcp-cloud',
    'terraform-iac',
    'ansible-automation',
    'linux-sysadmin',
    'ci-cd-github-actions',
    'prometheus-grafana',
    'vault-secret-mgmt',
    'penetration-testing',
    'siem-soc-monitoring',
    'bigquery-snowflake',
    'mlops-mlflow',
    'powerbi-tableau',
    'jira-confluence',
    'adobe-creative-suite',
    'motion-design-aftereffects',
    'excel-financial-modeling',
    'electronic-health-records',
    'autocad-structural-design',
    'cad-engineering',
    'revit-bim-modeling',
    'paid-acquisition-google-meta',
    'marketing-analytics-ga4',
    'lms-platform-admin',
    'warehouse-mgmt-wms',
    'playwright-e2e-testing',
    'storybook-design-tokens',
    'email-marketing-automation',
    'finite-element-analysis-fea',
    'scada-industrial-control'
);

-- Category 4: Business & Finance
UPDATE skills SET category_id = 'cat-business-finance' WHERE id IN (
    'financial-modeling',
    'corporate-finance',
    'market-competitor-analysis',
    'financial-statement-analysis',
    'corporate-valuation-dcf',
    'investment-portfolio-mgmt',
    'corporate-taxation-audit',
    'mergers-acquisitions',
    'conversion-rate-opt-cro',
    'hr-compensation-benefits',
    'supply-chain-optimization',
    'lean-six-sigma',
    'logistics-fleet-management',
    'logistics-customs-compliance',
    'procurement-contract-mgmt',
    'inventory-safety-stock',
    'six-sigma-black-belt',
    'investment-valuation-dcf',
    'fixed-income-bond-analytics',
    'derivatives-pricing',
    'risk-adjusted-return-sharpe',
    'forex-hedging',
    'growth-funnel-attribution'
);

-- Category 5: Domain Knowledge
UPDATE skills SET category_id = 'cat-domain-knowledge' WHERE id IN (
    'cybersecurity',
    'ux-design',
    'patient-care',
    'medical-compliance',
    'clean-energy',
    'compliance-iso-soc2',
    'user-research-interviews',
    'information-architecture',
    'accessibility-wcag',
    'clinical-triage-patient-care',
    'pharmaceutical-pharmacology',
    'healthcare-quality-assurance',
    'electrical-circuit-design',
    'thermodynamics-fluid-mechanics',
    'solar-pv-engineering',
    'environmental-impact-audit',
    'seo-technical-audit',
    'digital-marketing',
    'instructional-design-addie',
    'clinical-pharmacology',
    'medical-triage-emergency',
    'clinical-trial-management',
    'medical-device-compliance',
    'telehealth-systems',
    'hvac-building-automation'
);

-- Category 6: Communication & Soft Skills
UPDATE skills SET category_id = 'cat-comm-soft-skills' WHERE id IN (
    'communication',
    'problem-solving',
    'brand-strategy',
    'vendor-management',
    'content-copywriting-brand',
    'social-media-growth',
    'talent-acquisition-sourcing',
    'employee-relations-culture',
    'copywriting-landing-pages',
    'brand-positioning-pr',
    'influencer-marketing',
    'critical-thinking-logic',
    'cross-functional-collaboration',
    'negotiation-persuasion',
    'adaptability-resilience'
);

-- Category 7: Management & Leadership
UPDATE skills SET category_id = 'cat-mgmt-leadership' WHERE id IN (
    'product-mgmt',
    'agile',
    'scrum-agile-framework',
    'technical-roadmap-planning',
    'okr-kpi-tracking',
    'risk-management',
    'agile-coaching-safe',
    'change-management',
    'leadership-team-building',
    'strategic-thinking'
);

-- Fallback for any unexpected custom or legacy skills to Domain Knowledge
UPDATE skills SET category_id = 'cat-domain-knowledge' WHERE category_id IS NULL;

-- 5. ENFORCE NOT NULL ON CATEGORY_ID
ALTER TABLE skills MODIFY COLUMN category_id VARCHAR(64) NOT NULL;

-- 6. DROP OBSOLETE FREE-TEXT CATEGORY COLUMN
ALTER TABLE skills DROP COLUMN category;
