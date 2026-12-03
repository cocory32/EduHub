package com.example.eduhub.enrollment.application;

import com.example.eduhub.enrollment.api.dto.MyEnrollmentResponse;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 신청 내역 조회 (FR-07). */
@Service
public class MyEnrollmentQueryService {

  private final EnrollmentRepository enrollmentRepository;

  public MyEnrollmentQueryService(EnrollmentRepository enrollmentRepository) {
    this.enrollmentRepository = enrollmentRepository;
  }

  /** status가 null이면 전체. 최근 신청순. */
  @Transactional(readOnly = true)
  public List<MyEnrollmentResponse> find(Long employeeId, EnrollmentStatus status) {
    return enrollmentRepository.findMyEnrollments(employeeId, status).stream()
        .map(MyEnrollmentResponse::from)
        .toList();
  }
}
