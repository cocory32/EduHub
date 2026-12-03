-- NFR-03: 사원. 로그인(사번 + 비밀번호)과 역할(EMPLOYEE, ADMIN)에 쓴다.
CREATE TABLE employee (
    id            BIGSERIAL PRIMARY KEY,
    employee_no   VARCHAR(20)  NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    department    VARCHAR(50),
    password_hash VARCHAR(100),
    role          VARCHAR(20)  NOT NULL DEFAULT 'EMPLOYEE' CHECK (role IN ('EMPLOYEE', 'ADMIN'))
);
CREATE UNIQUE INDEX ux_employee_employee_no ON employee (employee_no);
