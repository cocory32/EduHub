-- D-09: 수료(COMPLETED)한 신청도 같은 회차 재신청을 막는다. V2의 인덱스를 COMPLETED 포함 조건으로 교체한다.
DROP INDEX uq_enrollment_active_session_employee;

CREATE UNIQUE INDEX uq_enrollment_holding_session_employee
    ON enrollment (session_id, employee_id)
    WHERE status IN ('CONFIRMED', 'WAITING', 'COMPLETED');
