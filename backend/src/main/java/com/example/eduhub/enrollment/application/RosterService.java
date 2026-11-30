package com.example.eduhub.enrollment.application;

import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionRepository;
import com.example.eduhub.course.domain.SessionNotFoundException;
import com.example.eduhub.enrollment.api.dto.CompletionFailure;
import com.example.eduhub.enrollment.api.dto.CompletionResult;
import com.example.eduhub.enrollment.api.dto.RosterEntryResponse;
import com.example.eduhub.enrollment.api.dto.RosterResponse;
import com.example.eduhub.enrollment.domain.CompletionNotStartedException;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.domain.RosterRow;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회차 명단 조회와 수료 처리 (FR-08).
 *
 * <p>수료 처리는 회차 행 락을 잡아 같은 회차의 취소·승급과 직렬화한다 (NFR-01).
 */
@Service
public class RosterService {

  private final EnrollmentRepository enrollmentRepository;
  private final CourseSessionRepository courseSessionRepository;
  private final Clock clock;

  public RosterService(
      EnrollmentRepository enrollmentRepository,
      CourseSessionRepository courseSessionRepository,
      Clock clock) {
    this.enrollmentRepository = enrollmentRepository;
    this.courseSessionRepository = courseSessionRepository;
    this.clock = clock;
  }

  /** 확정(수료 포함)과 대기(순번 순) 명단. */
  @Transactional(readOnly = true)
  public RosterResponse roster(Long sessionId) {
    CourseSession session =
        courseSessionRepository
            .findById(sessionId)
            .orElseThrow(() -> new SessionNotFoundException(sessionId));

    List<RosterRow> rows =
        enrollmentRepository.findRoster(
            sessionId,
            List.of(
                EnrollmentStatus.CONFIRMED, EnrollmentStatus.COMPLETED, EnrollmentStatus.WAITING));
    List<RosterEntryResponse> confirmed = new ArrayList<>();
    List<RosterEntryResponse> waiting = new ArrayList<>();
    for (RosterRow row : rows) {
      if (row.status() == EnrollmentStatus.WAITING) {
        waiting.add(toEntry(row, waiting.size() + 1));
      } else {
        confirmed.add(toEntry(row, null));
      }
    }
    return new RosterResponse(
        session.getId(),
        session.getCourse().getTitle(),
        session.getStartDate(),
        session.getCapacity(),
        confirmed,
        waiting);
  }

  /** 회차 시작일 당일부터 확정 신청만 수료 처리한다. 안 되는 사원은 사유와 함께 돌려준다 (D-05~D-07). */
  @Transactional
  public CompletionResult complete(Long sessionId, List<Long> employeeIds) {
    CourseSession session =
        courseSessionRepository
            .findByIdForUpdate(sessionId)
            .orElseThrow(() -> new SessionNotFoundException(sessionId));
    if (LocalDate.now(clock).isBefore(session.getStartDate())) {
      throw new CompletionNotStartedException(sessionId, session.getStartDate());
    }

    Set<Long> ids = new LinkedHashSet<>(employeeIds);
    // 취소 후 재신청 등으로 한 사원에게 여러 건이 있을 수 있어, 처리 가능한 상태를 우선해 한 건을 고른다.
    Map<Long, Enrollment> byEmployee = new LinkedHashMap<>();
    for (Enrollment e : enrollmentRepository.findBySessionIdAndEmployeeIdIn(sessionId, ids)) {
      byEmployee.merge(e.getEmployeeId(), e, (a, b) -> priority(b) < priority(a) ? b : a);
    }

    List<Long> completed = new ArrayList<>();
    List<CompletionFailure> failed = new ArrayList<>();
    for (Long employeeId : ids) {
      Enrollment enrollment = byEmployee.get(employeeId);
      if (enrollment == null) {
        failed.add(new CompletionFailure(employeeId, "이 회차 신청 내역 없음"));
        continue;
      }
      switch (enrollment.getStatus()) {
        case CONFIRMED -> {
          enrollment.complete();
          completed.add(employeeId);
        }
        case COMPLETED -> failed.add(new CompletionFailure(employeeId, "이미 수료 처리됨"));
        case WAITING -> failed.add(new CompletionFailure(employeeId, "대기 중인 신청"));
        case CANCELED -> failed.add(new CompletionFailure(employeeId, "취소된 신청"));
      }
    }
    return new CompletionResult(completed, failed);
  }

  private static int priority(Enrollment e) {
    return switch (e.getStatus()) {
      case CONFIRMED -> 0;
      case COMPLETED -> 1;
      case WAITING -> 2;
      case CANCELED -> 3;
    };
  }

  private static RosterEntryResponse toEntry(RosterRow row, Integer waitingNumber) {
    return new RosterEntryResponse(
        row.enrollmentId(),
        row.employeeId(),
        row.employeeNo(),
        row.name(),
        row.status().name(),
        waitingNumber);
  }
}
