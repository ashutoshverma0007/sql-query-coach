-- =============================================================================
-- SQL Query Coach - Sample Company Database Schema
-- Tables: departments, employees, projects, salaries
-- =============================================================================

CREATE TABLE IF NOT EXISTS departments (
    id          SERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    location    VARCHAR(100) NOT NULL,
    budget      NUMERIC(12, 2) NOT NULL CHECK (budget >= 0)
);

CREATE TABLE IF NOT EXISTS employees (
    id              SERIAL PRIMARY KEY,
    first_name      VARCHAR(50) NOT NULL,
    last_name       VARCHAR(50) NOT NULL,
    email           VARCHAR(120) NOT NULL UNIQUE,
    job_title       VARCHAR(100) NOT NULL,
    department_id   INT NOT NULL REFERENCES departments(id),
    hire_date       DATE NOT NULL,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS projects (
    id                SERIAL PRIMARY KEY,
    name              VARCHAR(120) NOT NULL UNIQUE,
    department_id     INT NOT NULL REFERENCES departments(id),
    lead_employee_id  INT REFERENCES employees(id),
    status            VARCHAR(30) NOT NULL CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED', 'ON_HOLD')),
    budget            NUMERIC(12, 2) NOT NULL CHECK (budget >= 0),
    start_date        DATE NOT NULL,
    end_date          DATE
);

CREATE TABLE IF NOT EXISTS salaries (
    id              SERIAL PRIMARY KEY,
    employee_id     INT NOT NULL REFERENCES employees(id),
    amount          NUMERIC(10, 2) NOT NULL CHECK (amount > 0),
    effective_from  DATE NOT NULL,
    effective_to    DATE
);
