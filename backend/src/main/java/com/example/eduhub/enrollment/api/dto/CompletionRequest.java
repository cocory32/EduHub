package com.example.eduhub.enrollment.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 한 번에 최대 200명까지 수료 처리한다. */
public record CompletionRequest(@NotEmpty @Size(max = 200) List<@NotNull Long> employeeIds) {}
