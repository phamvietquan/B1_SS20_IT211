CREATE DATABASE IF NOT EXISTS employee_management_system;
USE employee_management_system;

CREATE TABLE IF NOT EXISTS roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(50) UNIQUE NOT NULL
);

CREATE TABLE IF NOT EXISTS employees (
    employee_id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    active BOOLEAN DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS employee_roles (
    employee_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (employee_id, role_id),
    FOREIGN KEY (employee_id) REFERENCES employees(employee_id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS tokens (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    token_value VARCHAR(500) NOT NULL,
    token_type VARCHAR(50) NOT NULL DEFAULT 'BEARER',
    revoked BOOLEAN DEFAULT FALSE,
    expired BOOLEAN DEFAULT FALSE,
    employee_id BIGINT NOT NULL,
    FOREIGN KEY (employee_id) REFERENCES employees(employee_id) ON DELETE CASCADE
);

INSERT INTO roles (name) VALUES ('ADMIN');
INSERT INTO roles (name) VALUES ('USER');
INSERT INTO roles (name) VALUES ('MANAGER');

INSERT INTO employees (username, password, active) VALUES
('admin', '$2a$10$zEHz2Yg/uJ3Qfhyb97y0CORFbV4nC/tD6/PoppnucXVjOpS0CpNme', TRUE);

INSERT INTO employees (username, password, active) VALUES
('john_doe', '$2a$10$vWxzFY/yiD.nzNyo78rO3uI5r4nd7D1BaOs77chM8RYfEE34s7XSG', TRUE);

INSERT INTO employees (username, password, active) VALUES
('jane_smith', '$2a$10$7ETkE6484gyMjkUQPJYUs.sJsQP0dkt83jaqUmbQo7PpC5xOHPOOa', TRUE);

INSERT INTO employee_roles (employee_id, role_id)
SELECT e.employee_id, r.id FROM employees e, roles r
WHERE e.username = 'admin' AND r.name IN ('ADMIN', 'USER');

INSERT INTO employee_roles (employee_id, role_id)
SELECT e.employee_id, r.id FROM employees e, roles r
WHERE e.username = 'john_doe' AND r.name = 'USER';

INSERT INTO employee_roles (employee_id, role_id)
SELECT e.employee_id, r.id FROM employees e, roles r
WHERE e.username = 'jane_smith' AND r.name IN ('MANAGER', 'USER');

COMMIT;

