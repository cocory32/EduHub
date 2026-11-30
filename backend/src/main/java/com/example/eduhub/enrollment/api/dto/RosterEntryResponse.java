package com.example.eduhub.enrollment.api.dto;

/** 명단의 한 줄. waitingNumber는 대기자일 때만 값이 있다. */
public record RosterEntryResponse(
    Long enrollmentId,
    Long employeeId,
    String employeeNo,
    String name,
    String status,
    Integer waitingNumber) {}
