-- =============================================================================
-- SQL Query Coach - Realistic Seed Data (Idempotent)
-- =============================================================================

-- 1. Departments
INSERT INTO departments (id, name, location, budget) VALUES
    (1, 'Engineering',      'San Francisco', 1500000.00),
    (2, 'Product',          'New York',       650000.00),
    (3, 'Data Science',     'Seattle',        850000.00),
    (4, 'Human Resources',  'Austin',         320000.00),
    (5, 'Marketing',        'Chicago',        480000.00)
ON CONFLICT (id) DO NOTHING;

-- 2. Employees
INSERT INTO employees (id, first_name, last_name, email, job_title, department_id, hire_date, is_active) VALUES
    (1,  'Aarav',   'Sharma',    'aarav.sharma@company.com',    'Staff Backend Engineer',     1, '2020-03-15', TRUE),
    (2,  'Maya',    'Patel',     'maya.patel@company.com',      'Senior Frontend Engineer',   1, '2021-06-01', TRUE),
    (3,  'Liam',    'OConnor',   'liam.oconnor@company.com',    'Platform Engineer',          1, '2022-01-10', TRUE),
    (4,  'Sofia',   'Martinez',  'sofia.martinez@company.com',  'Engineering Manager',        1, '2019-08-20', TRUE),
    (5,  'Noah',    'Kim',       'noah.kim@company.com',        'Senior Product Manager',     2, '2020-11-02', TRUE),
    (6,  'Emma',    'Johnson',   'emma.johnson@company.com',    'Product Designer',           2, '2023-02-14', TRUE),
    (7,  'Priya',   'Nair',      'priya.nair@company.com',      'Lead Data Scientist',        3, '2020-05-18', TRUE),
    (8,  'Lucas',   'Weber',     'lucas.weber@company.com',     'Machine Learning Engineer',  3, '2022-09-05', TRUE),
    (9,  'Chloe',   'Nguyen',    'chloe.nguyen@company.com',    'Data Analyst',               3, '2023-07-10', FALSE),
    (10, 'Daniel',  'Brooks',    'daniel.brooks@company.com',   'HR Business Partner',        4, '2021-04-12', TRUE),
    (11, 'Hannah',  'Lee',       'hannah.lee@company.com',      'Technical Recruiter',        4, '2023-09-01', TRUE),
    (12, 'Ethan',   'Wright',    'ethan.wright@company.com',    'Growth Marketing Lead',      5, '2021-10-18', TRUE)
ON CONFLICT (id) DO NOTHING;

-- 3. Projects
INSERT INTO projects (id, name, department_id, lead_employee_id, status, budget, start_date, end_date) VALUES
    (1, 'Cloud Billing Migration',    1, 1,    'ACTIVE',    320000.00, '2025-01-15', NULL),
    (2, 'Design System Refresh',      2, 6,    'COMPLETED', 110000.00, '2024-04-01', '2024-11-30'),
    (3, 'Query Coach AI Assistant',   3, 7,    'ACTIVE',    250000.00, '2025-02-01', NULL),
    (4, 'Zero-Downtime DB Upgrade',   1, 3,    'PLANNED',   180000.00, '2026-01-10', NULL),
    (5, 'Employee Onboarding Portal', 4, 10,   'ON_HOLD',    75000.00, '2024-09-01', NULL),
    (6, 'Annual Developer Summit',    5, 12,   'COMPLETED', 140000.00, '2025-03-01', '2025-06-20'),
    (7, 'Customer Churn Predictor',   3, 8,    'ACTIVE',    195000.00, '2025-05-12', NULL)
ON CONFLICT (id) DO NOTHING;

-- 4. Salaries (effective_to IS NULL indicates the employee's current salary)
INSERT INTO salaries (id, employee_id, amount, effective_from, effective_to) VALUES
    -- Historical salaries (raises over time)
    (1,  1,  135000.00, '2020-03-15', '2022-03-14'),
    (2,  1,  155000.00, '2022-03-15', '2024-03-14'),
    (3,  4,  150000.00, '2019-08-20', '2022-08-19'),
    (4,  7,  130000.00, '2020-05-18', '2023-05-17'),
    (5,  5,  118000.00, '2020-11-02', '2023-11-01'),
    -- Current salaries
    (6,  1,  172000.00, '2024-03-15', NULL),
    (7,  2,  142000.00, '2021-06-01', NULL),
    (8,  3,  128000.00, '2022-01-10', NULL),
    (9,  4,  185000.00, '2022-08-20', NULL),
    (10, 5,  138000.00, '2023-11-02', NULL),
    (11, 6,  115000.00, '2023-02-14', NULL),
    (12, 7,  160000.00, '2023-05-18', NULL),
    (13, 8,  140000.00, '2022-09-05', NULL),
    (14, 9,   96000.00, '2023-07-10', '2025-01-31'),
    (15, 10, 102000.00, '2021-04-12', NULL),
    (16, 11,  88000.00, '2023-09-01', NULL),
    (17, 12, 112000.00, '2021-10-18', NULL)
ON CONFLICT (id) DO NOTHING;

-- Keep PostgreSQL sequences in sync with explicit IDs above
SELECT setval(pg_get_serial_sequence('departments', 'id'), COALESCE((SELECT MAX(id) FROM departments), 1));
SELECT setval(pg_get_serial_sequence('employees', 'id'),   COALESCE((SELECT MAX(id) FROM employees), 1));
SELECT setval(pg_get_serial_sequence('projects', 'id'),    COALESCE((SELECT MAX(id) FROM projects), 1));
SELECT setval(pg_get_serial_sequence('salaries', 'id'),    COALESCE((SELECT MAX(id) FROM salaries), 1));
