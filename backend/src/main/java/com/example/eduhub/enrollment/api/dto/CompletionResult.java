package com.example.eduhub.enrollment.api.dto;

import java.util.List;

/** 수료 처리 결과. 처리된 사원 id와, 처리하지 못한 사원과 사유 (D-06). */
public record CompletionResult(List<Long> completed, List<CompletionFailure> failed) {}
