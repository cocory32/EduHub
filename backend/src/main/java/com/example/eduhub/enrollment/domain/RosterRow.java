package com.example.eduhub.enrollment.domain;

/** FR-08 명단 projection. 신청과 사원 정보를 쿼리 한 번으로 읽는다. */
public record RosterRow(
    Long enrollmentId, Long employeeId, String employeeNo, String name, EnrollmentStatus status) {}
