-- FR-07, NFR-02: 내 신청 내역 조회(사원별, 상태 필터)
CREATE INDEX idx_enrollment_employee_status ON enrollment (employee_id, status);
