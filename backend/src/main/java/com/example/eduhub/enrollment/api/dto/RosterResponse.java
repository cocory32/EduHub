package com.example.eduhub.enrollment.api.dto;

import java.time.LocalDate;
import java.util.List;

/** 회차 명단. confirmed는 확정·수료자, waiting은 대기 순번 순 (FR-08). */
public record RosterResponse(
    Long sessionId,
    String courseTitle,
    LocalDate startDate,
    int capacity,
    List<RosterEntryResponse> confirmed,
    List<RosterEntryResponse> waiting) {}
