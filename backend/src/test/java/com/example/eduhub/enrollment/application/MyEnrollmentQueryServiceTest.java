package com.example.eduhub.enrollment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.example.eduhub.enrollment.api.dto.MyEnrollmentResponse;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.domain.MyEnrollmentRow;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MyEnrollmentQueryServiceTest {

  @Mock private EnrollmentRepository enrollmentRepository;
  @InjectMocks private MyEnrollmentQueryService service;

  private static MyEnrollmentRow row(long id, EnrollmentStatus status, Long rank) {
    return new MyEnrollmentRow(
        id, 10L, "과정", LocalDate.of(2026, 12, 15), "본관", status, rank, Instant.EPOCH);
  }

  @Test
  @DisplayName("사원 id와 status를 저장소에 넘기고 순서를 유지해 응답으로 바꾼다")
  void find_passesArgs_andConverts() {
    given(enrollmentRepository.findMyEnrollments(7L, EnrollmentStatus.WAITING))
        .willReturn(
            List.of(row(2L, EnrollmentStatus.WAITING, 2L), row(1L, EnrollmentStatus.WAITING, 1L)));

    List<MyEnrollmentResponse> result = service.find(7L, EnrollmentStatus.WAITING);

    verify(enrollmentRepository).findMyEnrollments(7L, EnrollmentStatus.WAITING);
    assertThat(result).extracting(MyEnrollmentResponse::enrollmentId).containsExactly(2L, 1L);
    assertThat(result).extracting(MyEnrollmentResponse::waitingNumber).containsExactly(2, 1);
  }

  @Test
  @DisplayName("status가 null이면 그대로 넘기고, 확정 신청의 순번은 null이다")
  void find_nullStatus() {
    given(enrollmentRepository.findMyEnrollments(7L, null))
        .willReturn(List.of(row(3L, EnrollmentStatus.CONFIRMED, 0L)));

    List<MyEnrollmentResponse> result = service.find(7L, null);

    assertThat(result).hasSize(1);
    assertThat(result.get(0).status()).isEqualTo("CONFIRMED");
    assertThat(result.get(0).waitingNumber()).isNull();
  }
}
