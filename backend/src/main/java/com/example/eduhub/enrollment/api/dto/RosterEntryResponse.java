package com.example.eduhub.enrollment.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** 명단의 한 줄. waitingNumber는 대기자일 때만 값이 있다. */
public record RosterEntryResponse(
    Long enrollmentId,
    Long employeeId,
    @Schema(description = "사번. 사원 정보가 없는 신청이면 null", nullable = true) String employeeNo,
    @Schema(description = "이름. 사원 정보가 없는 신청이면 null", nullable = true) String name,
    String status,
    @Schema(description = "대기 순번(1부터). 대기자가 아니면 null", nullable = true) Integer waitingNumber) {}
